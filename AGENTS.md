# InfoDev UI Alignment & Layout Rules

Every time a new UI card, tab, dialog, or widget is added or updated in InfoDev:
1. **TopBar Titles**: Keep `DrawerNavItem.topBarTitle` concise (under ~16 chars) so the TopBar title never truncates (`...`) next to the version badge, Share icon, and Donate pill.
2. **BentoCard Headers & Badges**: Keep card titles concise and let `BentoCard` enforce `Modifier.weight(1f)` on the title + `maxLines = 1, softWrap = false` on the badge pill so badges NEVER wrap vertically.
3. **Rows & Buttons**: Put `Modifier.weight(1f)` + `maxLines = 1, overflow = TextOverflow.Ellipsis` on left labels in custom `Row`s, and `maxLines = 1` on segmented/action buttons so labels stay crisp on a single line.
4. **Widgets**: Keep widget tile labels short and verify preview XML layouts align without clipping.
