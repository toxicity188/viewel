# #0011 Anvil title text inherited the bitmap decoration font in the first 26.4 framebuffer; letters appeared as missing glyph boxes.

- 2026-12-10T18:18:23Z `issue`: Anvil title text inherited the bitmap decoration font in the first 26.4 framebuffer; letters appeared as missing glyph boxes.
- 2026-12-10T18:18:26Z `attempt`: Placed decoration, space and localized title under an unstyled Component root. Repeated 26.4 captures in English and Korean. (worked)
- 2026-12-10T18:18:34Z `fix`: English framebuffer at docs/design-comparison/anvil-26.4-en.jpg shows a brass glyph and legible Profile Editor title above a separate editable Steve string.
