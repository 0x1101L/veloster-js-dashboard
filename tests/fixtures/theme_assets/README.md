# Test themes

These themes left the app on 2026-12-25. Only their JSON stays, because the tests use it to check
what the engine can still do: tonal surfaces, chamfered corners, blurred flat cards, inheritance and
the shared page shell. `tests/theme_fixtures.py` joins them with the bundled themes in a temporary
folder and borrows the Glass Dock fonts; the pictures are generated. Nothing here is packed into the APK.
