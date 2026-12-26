# Nova IPTV — Sports multi-provider integration

## Included in this patch

- Preserves the existing Settings > Sports tile and turns it into provider/settings controls.
- Adds Automatic, All Providers, and Manual modes.
- Persists provider switches, selected sports, selected football leagues, and refresh interval.
- Adds a network-scores tab to the existing Sports screen; existing playlist sports channels and EPG tabs remain in place.
- Adds provider-neutral match models, fallback orchestration, short in-memory caching, and cross-provider duplicate matching.
- Adds two active free adapters:
  - SportScore public widget endpoint for football, basketball, cricket, and tennis. The free tier requires visible attribution; the app displays a clickable Powered by SportScore credit when SportScore data is present.
  - OpenLigaDB `bl1` match endpoint for Bundesliga football only.
- API-Football and TheSportsDB are shown as future integrations and are intentionally disabled; they are not represented as working providers.

## Important limitations

- SportScore's endpoint response mapping is defensive but has not been verified against a live response in this build environment.
- OpenLigaDB currently covers Bundesliga (`bl1`) only, not all German or international leagues.
- The league selector filters the known competition labels; it is not yet populated dynamically from provider competition catalogs.
- The network tab currently shows fixtures/results returned by the providers. Detailed standings, scorers, player profiles, lineups, and match-event timelines are not part of this patch yet.
- No API keys are embedded in the APK. Providers that require credentials remain disabled until secure key-entry/storage is implemented.
- Sports networking is independent of VLC and Media3 and does not alter player engine selection.

## Build verification

A Gradle test/build was attempted but could not start because this environment could not resolve `services.gradle.org` to download the project's configured Gradle 9.3.1 distribution. No APK build or runtime test is claimed.
