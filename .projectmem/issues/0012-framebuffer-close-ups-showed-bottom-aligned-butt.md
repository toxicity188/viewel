# #0012 Framebuffer close-ups showed bottom-aligned button captions and top-aligned stat values. First Korean caption atlas changed the width of buttons and missed the left-edge click.

- 2026-12-10T18:38:28Z `issue`: Framebuffer close-ups showed bottom-aligned button captions and top-aligned stat values. First Korean caption atlas changed the width of buttons and missed the left-edge click.
- 2026-12-10T18:41:30Z `attempt`: Moved themed labels to the first hit strip with adjusted bitmap ascent, anchored Hangul source ink to the expected nine-pixel advance and reran the failing Korean edge click. (worked)
- 2026-12-10T18:41:39Z `fix`: 41 framebuffer button captions passed the one-pixel margin tolerance. Stats text and timeline digits passed. English and Korean Canvas scenarios including left-edge clicks passed on Paper 26.4 build 58.
