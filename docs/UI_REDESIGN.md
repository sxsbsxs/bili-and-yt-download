# Native UI redesign contract

## Product truth
This is a privacy-focused universal media downloader. It accepts pasted links, shared text, multiple URLs and search terms; resolves media through independent source engines; lets the user inspect available formats; then manages persistent download tasks and local files. Bilibili and YouTube are supported sources, not the visual identity. No ads or telemetry are part of the product.

## Experience structure
- Home: one dominant intake surface. Paste, clear, inspect recognized links and start parsing or search. Recent activity is secondary.
- Download options: source recognition, metadata, playlist or collection selection, format choice and per-download media options remain in one preparation flow. The bottom action stays visible and reflects the current selection.
- Downloads: active, queued, completed and issue states; search; task details; pause, resume, retry, cancel and completed-file actions.
- Settings: searchable categories for download behavior, network, media processing, storage, accounts, appearance, runtime and diagnostics.
- Accounts: YouTube uses the in-app WebView Cookie flow; credentials remain in encrypted profile storage. Bilibili authorization remains separate.
- Player: focused dark local-media playback using Media3.

## Visual system
- Material 3 is the interaction and navigation foundation, tuned to a YTDLnis-style "premium" feel: tonal cards without heavy outlines, floating rounded filter pills, a large filled primary action, and generous rounding (20–32dp).
- One unified rose palette (default `#CC3366`, soft pink-tinted neutral surfaces) drives every screen, card, pill, button, launcher icon and window background in light, dark and OLED modes. User-selectable accents only swap the same palette's primary role. Source brand colors are never page backgrounds or primary actions.
- Bold sans-serif typography everywhere (no thin weights, no serif display faces); compact headings, medium-weight body copy, tabular progress numbers.
- Media thumbnails and task information lead; cards are used only when they establish a useful interaction boundary.
- 48dp touch targets; clear status semantics; keep task controls adjacent to their task. Do not repeat counts or page titles across the app bar and screen body, and avoid explanatory intros — labels and short hints only.
- The root reads the live navigation-bar inset before any Scaffold consumes insets, so the bottom dock always clears gesture pills and three-button system bars with an extra gap. Sub-pages inside the root scaffold rely on that consumed padding instead of adding it twice.
- Use progressive disclosure for advanced parser and account configuration.

## Non-regression constraints
- Preserve Room task records and the existing download state machine.
- Preserve engine routing, Bilibili native resolution, yt-dlp format probing, playlist and collection expansion, and format validation.
- Preserve encrypted Cookie storage, WebView login, PO Token flow and redacted diagnostics.
- Do not persist signed media CDN URLs in task records.
- Do not claim a source or format is available until the resolver confirms it.

## Verification gates
- Run Android Lint, unit tests and debug APK assembly.
- Verify phone navigation, the format-selection sticky action, all four download states, settings search and detail pages, account login surfaces, both themes and long text at increased font scale.
- CI does not replace real-device verification of WebView login, playback codecs, storage permissions or live source extraction.
