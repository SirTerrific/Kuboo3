---
type: security
title: Credential Storage
description: How Kuboo3 encrypts the saved server list (including the HTTP Basic password) with an AndroidKeyStore AES-GCM key, the enc1 value format, migration from plain JSON, and what happens when the key is lost or the keystore fails.
tags: [security, encryption, keystore, preferences, credentials]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-e91e1af6abb36669c42fb8fb
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/util/CredentialCipher.kt
  - id: openwiki-source-5c5e88caa0d4493761dd7602
    resource: repo://app/src/main/java/com/sethchhim/kuboo_client/util/SharedPrefsHelper.kt
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Credential Storage

<!-- openwiki: broken internal link [/openwiki/ubooquity/session-and-authentication.md] link "/openwiki/ubooquity/session-and-authentication.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
The saved server list holds each server address and the password used for HTTP Basic authentication. It is stored as one JSON string in shared preferences, and `CredentialCipher` encrypts that string before it is written. `SharedPrefsHelper` is the only caller: `saveServerList` encrypts and `getServerList` decrypts. Where the credentials are later used to sign in is covered in [Session and Authentication](/openwiki/ubooquity/session-and-authentication.md).

## Format and key

- The stored value is `enc1:` followed by Base64 of a 12-byte IV and the AES-GCM ciphertext (128-bit tag, no padding). The `enc1` prefix versions the format.
- The AES key is created on first use in the AndroidKeyStore under the alias `kuboo_credentials`, with GCM block mode and no padding, and is never exported. A copy of the preferences file from a backup, device transfer or unlocked bootloader cannot be decrypted without the original device's key.

## Migration from plain text

`decrypt` returns any value that lacks the `enc1:` prefix unchanged. Installs that saved the list as plain JSON before encryption existed keep working, and the list becomes encrypted the next time it is saved.

## Failure behavior

The code distinguishes a key that is gone for good from a keystore that is failing for now.

| Situation | `decrypt` result | Effect |
| --- | --- | --- |
| Key lost: authentication tag mismatch, key permanently invalidated, unrecoverable key, or a corrupt or too-short value | empty string | The app starts with an empty server list rather than parsing ciphertext as server addresses. |
| Any other keystore error | `null` | `getServerList` returns an empty list and marks the list unreadable. |
| Encryption fails | the plain text | The list is stored unencrypted, a deliberate choice: losing the user's servers on an unexpected keystore error was judged worse than storing in the clear. The failure is logged. |

While the list is marked unreadable, `saveServerList` refuses to write and logs an error. Without that guard, a transient keystore failure would show an empty list, and the next save (for example when a server is chosen or added) would overwrite the real stored list with an empty one. Once a later read succeeds, the flag clears and saving works again. A permanently lost key is the opposite case: decrypt returns an empty string, the list is treated as readable and empty, and the user adds servers again.

## Consequences and cautions

- Only the server list is encrypted. Other preferences are stored normally.
- Credentials also appear in memory inside `Login` objects and in the Authorization header built for each request; the encryption protects data at rest only.
- Server credentials must never be logged or written into wiki pages or test fixtures; log messages in this class carry only exception text.
- Changing the format needs a new prefix (for example `enc2:`) and a `decrypt` branch for the old one, since existing installs hold `enc1:` values.
