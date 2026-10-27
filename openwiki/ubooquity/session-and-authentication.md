---
type: security
title: Session and Authentication
description: How Kuboo3 authenticates to Ubooquity — HTTP Basic on every request, the Ubooquity 3 cookie session obtained through the web login form with an HMAC-SHA256 hash, per-server cookie storage, and automatic re-sign-in when the server forgets the session.
tags: [ubooquity, authentication, session, cookies, okhttp]
verified:
  - by: openwiki/0.7.2
    at: 2026-10-27T17:53:03.066Z
sources:
  - id: openwiki-source-057395857c6829555ac7a11f
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/client/OkHttpClientFactory.kt
  - id: openwiki-source-1b04b896b44f8ffee167734f
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/client/UbooquitySessionInterceptor.kt
  - id: openwiki-source-6835bc0bd3e77eb5d191301d
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_Authenticate.kt
  - id: openwiki-source-149a9031c4a4d79ce2d242a9
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/task/Task_RemoteUserApiPut.kt
  - id: openwiki-source-dd3ba077af4029cfa34ee1e8
    resource: repo://libs/kuboo_remote/src/main/java/com/sethchhim/kuboo_remote/util/Authentication.kt
generated: { by: "claude-code", at: "2026-10-27T17:53:03.066Z" }
---

# Session and Authentication

Ubooquity with user management enabled needs two different kinds of credential, and the client supplies both.

## Basic authentication

<!-- openwiki: broken internal link [/openwiki/security/credential-storage.md] link "/openwiki/security/credential-storage.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Every request built by the client carries an `Authorization: Basic …` header made from the saved username and password (`Authentication.getAuthorizationHeaderValue`). This is enough for the OPDS feeds, downloads and the bookmark API. The saved credentials come from the encrypted server list described in [Credential Storage](/openwiki/security/credential-storage.md).

## The page endpoint needs a cookie session

<!-- openwiki: broken internal link [/openwiki/ubooquity/remote-client-and-opds.md] link "/openwiki/ubooquity/remote-client-and-opds.md" is root-absolute, which no real consumer resolves against the repository root (not a coding agent reading the page, not GitHub's Markdown renderer, not a local viewer); use a path relative to this file instead. Fix the href or restore the target, then delete this comment. -->
Ubooquity 3's `/pagereader/` endpoint, used for page images and covers (see [Remote Client and OPDS Access](/openwiki/ubooquity/remote-client-and-opds.md)), ignores the Basic header and checks for a `UbooquitySession` cookie. Fetching the OPDS feed does not issue one. Without a session the server returns an "Authentication error" PNG with status 200, so every page and cover became that image and nothing looked like a failure. `UbooquitySessionInterceptor` closes that gap transparently, with no changes at the call sites, because every request already carries the Basic header, including those made by Glide.

### Sign-in

For requests whose path starts with `/pagereader/` the interceptor:

1. checks the cookie jar for a `UbooquitySession` cookie for that host;
2. if there is none, takes the username and password from the request's own Basic header, loads the library root page and reads the `serversalt` and `servertime` values from the login form;
3. computes `hash = hmac_sha256(hmac_sha256(password, serversalt), servertime)`, hex encoded, so the password itself is never posted;
4. posts `login`, `servertime` and `hash` to the root, and the reply sets the session cookie, which the cookie jar then sends on later requests.

If the root page has no salt or time fields, the server does not use user management and the interceptor does nothing. If sign-in does not yield a session, a warning is logged and the request proceeds unauthenticated. The sign-in is synchronized so concurrent page loads do not each log in.

### Renewal when the server forgets the session

After a restart or timeout, the server answers an unknown cookie with the error image and status 200, so the status code cannot signal the problem. The interceptor recognises the error by its content type (`image/png`) and exact size (11,928 bytes, as served by Ubooquity 3.1.0), drops the stale cookie, signs in once more and retries the request. Under the same lock it checks whether another request has already renewed the session, so a burst of failing page loads causes one new sign-in, not many. A server version that serves a different error image will not be detected until the constant is updated, and in that case the session is simply not renewed.

### Cookie storage

`HostCookieJar` keys cookies by host and port, not by full URL. Keying by URL meant a session issued while fetching the feed was never returned to the page endpoint at a different path. Each server keeps its own cookies, which also keeps two servers on one host but different ports apart. The store is concurrent, merges new cookies by name so one response does not wipe the host's other cookies, and ignores expired cookies on load. Cookies live in memory only and are lost when the process ends.

## The older explicit authentication task

`Task_Authenticate` performs the same salt-and-time login on demand and reports success as a `LiveData<Boolean>`. The bookmark write task uses it to sign in again and retry once after a 401. Both implementations use the same hash scheme, so a change in Ubooquity's login form has to be fixed in both places.

## Tests

Unit tests in `kuboo_remote` run a mock server to verify that sign-in happens once and the session is reused across requests, that the client signs in again when the server forgets the session, and that cookies stay separate per server.

## Operational notes

- A server with user management disabled never shows the login form, so none of this runs; page streaming works with Basic or no authentication.
- To reproduce session problems locally, enable user management in the Ubooquity preferences and restart the server; restarting also discards sessions, which exercises the renewal path.
