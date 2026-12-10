# #0003 Oversized bitmap source cell leaves journal background invisible on Minecraft 26.4

- 2026-12-10T14:10:03Z `issue`: Oversized bitmap source cell leaves journal background invisible on Minecraft 26.4 [resource-pack/BitmapFont]
- 2026-12-10T14:10:07Z `attempt`: Split 352x224 journal panel into two source cells and validate the 256-pixel source limit separately from logical height. (worked)
- 2026-12-10T14:10:12Z `fix`: 26.4 original screenshot contained 1664/832 marker pixels for 128/256 source edges at height 512 and zero for 512x512, 256x257 and 257x256.
