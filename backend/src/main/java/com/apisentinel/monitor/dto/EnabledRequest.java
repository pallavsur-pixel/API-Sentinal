package com.apisentinel.monitor.dto;
import jakarta.validation.constraints.NotNull;
public record EnabledRequest(@NotNull Boolean enabled) { }
