# Login and startup

The first WebView frame is a neutral startup status. The native `state` event supplies the saved device mode, encrypted-account metadata and the `selected` account key. A missing device mode still requires the one-time chooser. Once mode is known, the frontend attempts `selected` (or the first remaining account if that key was removed) once. It keeps the library and account chooser hidden during the attempt.

`Provider.login()` must complete before MainActivity writes newly entered credentials to the vault, updates `options.selected`, or emits `connected`. Rejected attempts do not replace the last successful account. Network/auth errors end the startup state and offer explicit retry, editing that account or choosing another. There is no background login retry loop.

Xtream account authorization is determined by the provider's `user_info.auth` and account status. A player cannot independently prove that a particular username versus password is wrong; a provider rejection marks both. HTTP access rejections mention host and credentials rather than claiming a specific incorrect field. Missing Xtream response structure is distinguished from rejected credentials. MAC profile checks honor explicit rejection/blocking and do not equate a handshake token with a valid account.

Search fields remain in their own section, collapsed behind a toolbar icon. Queries and focused items survive view reconstruction. Movie/series collection filters are moved into the category panel without changing account-local favorites/history storage.
