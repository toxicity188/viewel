# Verification levels

The automated tests exercise state ownership and YAML compilation. Compiling the Paper module verifies linkage at compile time. The following checks require a Paper server and a real client.

| Interaction | Expected observation |
| --- | --- |
| Open profile, select equipment, then go back | Parent frame returns with its locals. |
| Press Escape, then invalidate state | The closed screen stays closed. |
| Open another plugin's screen, then invalidate or close Viewel | The foreign screen remains visible. |
| Type text, then invalidate equipment | The engine does not replace the input dialog. |
| Submit a stale or repeated callback | No action runs on the replacement frame. |
| Quit, disable the host, or wait five minutes | Logical session closes and callbacks become inactive. |

The 26.3 client run verified navigation, Escape, inventory preservation and editing during invalidation. See [client testing](client-testing.md) for measurements and outstanding scenarios. No compatibility claim is made for Folia, Spigot or older Paper builds.
