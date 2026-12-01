# Android release signing

The earlier preview workflow used Android debug signing on fresh hosted runners. That did not guarantee the same certificate between runs. Android requires the same package name and signing identity for updates.

The distribution package remains `com.wriggleblast.game.v2preview`. v0.5.1 increases versionCode to 8, builds the unsigned release, aligns and signs it with a persistent release key, verifies the APK signature and checks the certificate fingerprint against the pinned SHA-256:

`6f41997e62083629881341b34db097dc89dd4fb7c7100f7950ab09acff544555`

One-time setup: save the privately supplied JSON signing bundle as GitHub Actions repository secret `WRIGGLE_SIGNING_BUNDLE`. Keep a secure offline backup. Do not commit the bundle, password or private key. Then run the Android workflow on `feat/v2-redesign`. CI intentionally fails before publication if the secret is missing or the signing identity differs. Never regenerate the key automatically. Increment versionCode for subsequent releases.

Migration: older APKs signed with a different temporary key cannot be updated in place without their original private key. Android requires a one-time uninstall of that older installation (which clears local settings). After migration to this pinned identity, subsequent releases use the same certificate and package. Actual installation on a device must still be verified.
