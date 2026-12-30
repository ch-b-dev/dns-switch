package com.boufnar.dnsswitch.setup;

interface IGrantService {
    // Shizuku calls this number to stop the service
    void destroy() = 16777114;

    boolean grant(String packageName, int userId) = 1;

    boolean allowRestricted(String packageName, int userId) = 2;
}
