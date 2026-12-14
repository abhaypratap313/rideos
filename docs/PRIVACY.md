# Privacy

RideOS has no advertising or analytics SDK and no RideOS account/backend.

- GPS is used for speed, ride recording and stationary checks. Tracks and settings are stored in app-private storage. GPX exports and ride-card images are written where you choose; they can contain precise location.
- Weather refresh sends current latitude and longitude to `api.open-meteo.com` over HTTPS, with timeouts, then caches the response locally. The weather panel explains this before refresh. Open-Meteo's own terms and privacy practices apply.
- The bundled Maps artwork is offline sample geography. It does not send location to a tile server.
- Navigation apps, receiver apps and Play Store are separate applications with their own permissions and privacy policies.
- Android location, network/Bluetooth state, foreground service and overlay permissions support the visible features. On Android 9, photo export may ask for storage permission.
- The admin PIN is stored as a salted PBKDF2-derived hash. It protects RideOS settings, not the entire operating system. The legacy device-admin declaration exists for compatibility with earlier builds; the floating ball and automated standby no longer need it.
- Repository source contains no developer device backup, private settings, actual ride recordings or signing key.

Review and redact exported files before sharing them. Clearing RideOS storage or uninstalling deletes app-private settings and rides; export first if you need them.
