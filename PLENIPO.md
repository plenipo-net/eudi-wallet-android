# EUDI reference wallet, Plenipo test build

This fork of [eudi-app-android-wallet-ui](https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui)
adds what is needed to approve a [Plenipo](https://plenipo.net) mandate: a mandate for an AI agent,
carried as OpenID4VP transaction data of type `plenipo_mandate`, which the person reads and approves
in the wallet and which a bank then verifies. It is a test build for the Plenipo sandbox, not a product,
and it is not endorsed by the European Commission. Licence: EUPL-1.2, as upstream.

## What changes

- `plenipo_mandate` is declared as a transaction data type (`TransactionDataType.raw`), next to the QES
  types, in the dev and demo wallet configurations.
- The consent screen shows every field of the mandate that limits the agent: purpose, actions,
  counterparties (or "any"), payee accounts with IBAN and holder, limits per operation, in total and per
  calendar day, week and month, the number of payments allowed, the amount above which each payment needs a confirmation in the wallet,
  validity, delegation, the legal person when there is one, and the mandate id. Since library 0.11 this
  also covers the one-time mandate that confirms a single payment above that amount (spec section 6.2).
  A payee name with control or format characters, such as a right-to-left override, or an IBAN that is
  not in electronic form with a valid check is declined, so the person reads what the bank compares. The bank checks the hash of exactly these bytes. A mandate with
  a member this build does not know is not shown in part: the request is declined, as upstream does for
  transaction data it cannot display.
- Relying parties are authenticated against the CA of the Plenipo sandbox platform
  (`resources-logic/src/main/res/raw/plenipo_sandbox_rp_ca.pem`, published at
  https://platform.sandbox.plenipo.net/rp-ca.pem) and the CA of the Plenipo Enterprise demo
  (`plenipo_enterprise_rp_ca.pem`, published at https://app.enterprise.plenipo.net/rp-ca.pem) instead
  of the EU list of relying party access certificate providers, which neither is on. Other verifiers are
  therefore not trusted by this build.
- Application id `net.plenipo.eudiwallet` and name "EUDI Wallet (Plenipo test)", so it installs next to
  the EU app and is not mistaken for it.

## Build

GitHub Actions (`.github/workflows/plenipo-build.yml`) runs the unit tests and builds the dev and demo
debug APKs on every push; download them from the run's artifacts, or from a `plenipo-v*` release.
Locally: `./gradlew :app:assembleDevDebug` with JDK 17 and the Android SDK.

### Signed build

A `plenipo-v*` tag, or a manual run of the workflow, also builds `plenipo-eudi-wallet-dev-release-signed.apk`:
the dev flavor in release mode, signed with the Plenipo key, with `signing-certificate.txt` giving the
certificate fingerprint. Every signed build has the same signature, so it updates in place instead of
having to be uninstalled. The key is three repository secrets, set once by a maintainer:

```sh
keytool -genkeypair -v -keystore plenipo-wallet.jks -alias plenipo-wallet \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Plenipo test wallet, O=Plenipo, C=IT"
# keytool asks for one password: use the same for the store and the key.
base64 -i plenipo-wallet.jks | gh secret set ANDROID_KEYSTORE_BASE64 -R plenipo-net/eudi-wallet-android
gh secret set ANDROID_KEY_ALIAS -R plenipo-net/eudi-wallet-android --body plenipo-wallet
gh secret set ANDROID_KEY_PASSWORD -R plenipo-net/eudi-wallet-android   # prompts for the password
```

Keep `plenipo-wallet.jks` and its password outside the repository, in a password manager: without them no
later build can update an installed one. Without the secrets the workflow builds the debug APKs only.

## Try it

These steps passed end to end on 15 November 2026 with `plenipo-v0.1.2` on the Android emulator
(plenipo-net/plenipo#44).

1. Install `app-dev-debug.apk` from the latest `plenipo-v*` release on an Android emulator or phone (drag
   it onto the emulator window). Uninstall an earlier build first from Settings › Apps: each CI build is
   signed with a different debug key.
2. Set the PIN, then Add document › under **issuer.eudiw.dev** › "PID Combined" › the country form ›
   given name Maria, family name Rossi, birth date 12 March 1984, IT. The form reads the date day
   first: type **12/03/1984**. Before approving anything, open "PID (SD-JWT VC)" in Documents and check
   that it shows 12 Mar 1984. The sandbox bank finds the account by given name, family name and birth
   date: with any other value the verifier allows the payment and the bank answers that it holds no
   account for that person (the other sandbox account is Luca Bianchi, 2 November 1979).
   "PID Combined" under issuer-backend.eudiw.dev has not been tried end to end yet.
3. Ask for a mandate: in Claude or another MCP client with the Plenipo sandbox MCP server, or from
   https://sandbox.plenipo.net. Open `https://platform.sandbox.plenipo.net/requests/<id>` in the
   device's browser and tap "Open in a wallet on this device", or scan the QR code on that page.
4. Choose **"PID (SD-JWT VC)"**, read the mandate and approve it **within 10 minutes** of the request.
   Open the request in this wallet app, not in the sandbox wallet in the browser: a payment confirmation
   must come from the same PID as the mandate, or the bank refuses it with `CONFIRMATION_INVALID`.
5. The agent's payments are then allowed or refused by the bank within the mandate.

Open points are tracked in https://github.com/plenipo-net/plenipo/issues/35.
