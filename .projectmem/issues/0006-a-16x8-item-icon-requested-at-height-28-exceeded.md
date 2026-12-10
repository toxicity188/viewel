# #0006 A 16x8 item icon requested at height 28 exceeded the Equipment slot width and painted over the Empty caption on the 26.4 client.

- 2026-12-10T15:43:49Z `issue`: A 16x8 item icon requested at height 28 exceeded the Equipment slot width and painted over the Empty caption on the 26.4 client.
- 2026-12-10T15:47:08Z `attempt`: Retry item sprite resolution at a width-constrained height. compare-design.mjs locates the gold border in the real 26.4 capture. (worked)
- 2026-12-10T15:47:12Z `fix`: Final Equipment capture detects the empty sprite at x=140–155 inside its well x=129–167. Scene RGB error fell from 20.59 in the intermediate capture to 18.15.
