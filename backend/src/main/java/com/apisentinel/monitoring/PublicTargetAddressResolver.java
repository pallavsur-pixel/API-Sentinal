package com.apisentinel.monitoring;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Resolves once, rejects any non-public answer, and passes the exact answer to the HTTP socket resolver. */
@Component
public class PublicTargetAddressResolver implements TargetAddressResolver {
    private final AddressLookup addressLookup;
    public PublicTargetAddressResolver() { this(InetAddress::getAllByName); }
    public PublicTargetAddressResolver(AddressLookup addressLookup) { this.addressLookup = addressLookup; }

    @Override public PinnedAddresses resolve(URI uri) throws UnknownHostException {
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) || host == null || uri.getUserInfo() != null)
            throw new UnsafeTargetException("Only HTTP or HTTPS URLs with a hostname are allowed.");
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (normalizedHost.startsWith("[") && normalizedHost.endsWith("]")) normalizedHost = normalizedHost.substring(1, normalizedHost.length() - 1);
        if (normalizedHost.contains("%") || normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost")
                || normalizedHost.endsWith(".local") || normalizedHost.endsWith(".internal")
                || normalizedHost.endsWith(".home.arpa") || normalizedHost.equals("metadata")
                || normalizedHost.equals("metadata.google.internal") || (!normalizedHost.contains(":") && !isIpv4Literal(normalizedHost) && !normalizedHost.contains(".")))
            throw new UnsafeTargetException("The destination hostname is not public.");

        InetAddress[] addresses = addressLookup.resolve(normalizedHost);
        if (addresses.length == 0 || Arrays.stream(addresses).anyMatch(address -> !isPublic(address)))
            throw new UnsafeTargetException("The destination resolves to a non-public address.");
        return new PinnedAddresses(normalizedHost, addresses);
    }

    public static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] b = address.getAddress();
        if (address instanceof Inet4Address) {
            int a = b[0] & 0xff, second = b[1] & 0xff, third = b[2] & 0xff;
            if (a == 0 || a == 10 || a == 127 || a >= 224) return false;
            if (a == 100 && second >= 64 && second <= 127) return false; // Shared address space
            if (a == 169 && second == 254) return false;
            if (a == 172 && second >= 16 && second <= 31) return false;
            if (a == 192 && (second == 0 || second == 168) || (a == 192 && second == 88 && third == 99)) return false;
            if (a == 198 && (second == 18 || second == 19 || second == 51 && third == 100)) return false;
            if (a == 203 && second == 0 && third == 113) return false;
            return true;
        }
        if (address instanceof Inet6Address) {
            // Only accept global-unicast 2000::/3; reject protocol, documentation and transition ranges.
            if ((b[0] & 0xe0) != 0x20) return false;
            if ((b[0] & 0xff) == 0x20 && (b[1] & 0xff) == 0x01) {
                int third = b[2] & 0xff, fourth = b[3] & 0xff;
                if ((third == 0 && fourth <= 1) || (third == 0x0d && fourth == 0xb8)) return false;
            }
            if ((b[0] & 0xff) == 0x20 && (b[1] & 0xff) == 0x02) return false; // 6to4 transition
            if ((b[0] & 0xff) == 0x3f && (b[1] & 0xf0) == 0xf0) return false; // Documentation prefix
            return true;
        }
        return false;
    }

    private static boolean isIpv4Literal(String host) { return host.matches("[0-9.]+"); }
    @FunctionalInterface public interface AddressLookup { InetAddress[] resolve(String hostname) throws UnknownHostException; }
}
