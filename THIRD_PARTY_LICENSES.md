# Third-party licenses

AstroVeda is released under **AGPL-3.0** (see `LICENSE`). It bundles or depends
on the following third-party components.

| Component | Use | License |
|-----------|-----|---------|
| **Swiss Ephemeris** (Java port `de.thmac.swisseph`, dep `com.github.krishnact:swisseph`) | On-device planetary/ascendant calculations (kundli, dasha, transits, vargas) | **AGPL-3.0** or commercial. We comply via **AGPL-3.0** — this is why AstroVeda itself is AGPL-3.0. |
| **GeoNames** place data (`app/src/main/assets/cities_in.db`, ~547k Indian places) | Offline birthplace search (lat/long + timezone) | **CC BY 4.0** — "© GeoNames" (https://www.geonames.org). |
| **Spectral** & **Poppins** fonts (`app/src/main/res/font/`) | Brand typography | **SIL Open Font License 1.1** |
| **Jetpack Compose / AndroidX / Material 3** | UI toolkit | Apache License 2.0 |
| **Firebase SDKs** (`firebase-ai`, `firebase-auth`, App Check) | AI (Gemini) chat & predictions, authentication, abuse protection | Apache License 2.0 |
| **Kotlin**, **kotlinx.coroutines**, **kotlinx.serialization** | Language & libraries | Apache License 2.0 |
| **OkHttp** (`okhttp`, `okhttp-sse`) | Networking (optional self-host backend path) | Apache License 2.0 |
| **desugar_jdk_libs** | `java.time` backport (minSdk 24) | GPL-2.0-with-classpath-exception |

## AGPL-3.0 network-use clause (§13)

Because Swiss Ephemeris is AGPL-3.0, AstroVeda is too. AGPL §13 requires that
users who interact with the software over a network be able to obtain its
**complete corresponding source code**. We satisfy this by publishing the full
source in a public repository and linking to it from the app's **Profile →
About** screen.

> Source repository: _<add your public repo URL here>_

## Notes

- The `astrocore/` engine is validated against a Python reference
  (`engine/`) using golden vectors; both are included in the source distribution.
- Removing the Swiss Ephemeris dependency (e.g. replacing it with a
  permissively-licensed ephemeris) would allow relicensing under a non-copyleft
  license, should that ever be desired.
