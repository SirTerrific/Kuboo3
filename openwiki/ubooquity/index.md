# Files

- [Remote Client and OPDS Access](remote-client-and-opds.md) - How the kuboo_remote module talks to Ubooquity 2 and 3 — task-per-request design, the shared OkHttp client, OPDS feed parsing, link resolution, page streaming through /pagereader, and the bookmark user-api.
- [Session and Authentication](session-and-authentication.md) - How Kuboo3 authenticates to Ubooquity — HTTP Basic on every request, the Ubooquity 3 cookie session obtained through the web login form with an HMAC-SHA256 hash, per-server cookie storage, and automatic re-sign-in when the server forgets the session.
