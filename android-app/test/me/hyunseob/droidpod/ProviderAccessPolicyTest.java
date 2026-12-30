package me.hyunseob.droidpod;

final class ProviderAccessPolicyTest {
    private ProviderAccessPolicyTest() {
    }

    static void run() {
        int app = 10101;
        Check.that(ProviderAccessPolicy.isUidAllowed(app, app), "own uid");
        Check.that(ProviderAccessPolicy.isUidAllowed(2000, app), "shell uid");
        Check.that(ProviderAccessPolicy.isUidAllowed(0, app), "root uid");
        Check.that(!ProviderAccessPolicy.isUidAllowed(99999, 10101), "other uid");
    }
}