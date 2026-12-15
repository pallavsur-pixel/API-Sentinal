package com.apisentinel.monitoring;

import java.net.InetAddress;
import java.net.URI;

public interface TargetAddressResolver {
    PinnedAddresses resolve(URI uri) throws Exception;
    record PinnedAddresses(String host, InetAddress[] addresses) {
        public PinnedAddresses { addresses = addresses.clone(); }
        @Override public InetAddress[] addresses() { return addresses.clone(); }
    }
}
