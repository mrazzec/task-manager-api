package com.taskmanager.security;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TrustedProxyChecker {

    private final Set<String> trustedIps = new HashSet<>();

    TrustedProxyChecker(List<String> config) {
        if (config != null) {
            for (String s : config) {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) {
                    trustedIps.add(trimmed);
                }
            }
        }
    }

    boolean isTrusted(String remoteAddr) {
        return remoteAddr != null && !remoteAddr.isBlank() && trustedIps.contains(remoteAddr);
    }
}
