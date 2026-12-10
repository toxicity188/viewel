# #0013 The first full 176x166 journal anvil background occluded the native text while item stacks remained visible on Minecraft 26.4.

- 2026-12-10T18:55:41Z `issue`: The first full 176x166 journal anvil background occluded the native text while item stacks remained visible on Minecraft 26.4.
- 2026-12-10T18:55:44Z `attempt`: Preserved the native EditBox with a 106x13 aperture at (61,21) in the full-size title skin. (worked)
- 2026-12-10T18:55:48Z `fix`: The 26.4 framebuffer contains 63 bright input pixels, 54 left-stack pixels and 54 output-stack pixels. Korean draft capture shows the editable name and cursor; save and cancel scenario passed.
