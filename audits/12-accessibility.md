# 12 · Interface and accessibility

**Ready with limitations for review.** The [initial checks](https://github.com/Nrajesh0/potatomath/actions/runs/50222682212) passed. The [expanded checks](https://github.com/Nrajesh0/potatomath/actions/runs/50222989426) passed on [e9af981](https://github.com/Nrajesh0/potatomath/tree/e9af9819e07f55cb82215a960281aea68a2a2e62). GitHub ran Android debug assembly, unit and Robolectric tests, optimized developer assembly and mapping checks, 134 Worker tests, 14 Firestore rules tests, 19 emulator tests and three deployment checks. No live account or deployment was involved.

Four new Compose tests use a 272 dp wide container and 2× font scale. They cycle through all five dock selections, scroll to a different Store option, operate the reminder and time action independently inside a synthetic 180 dp tall sheet and reach both result buttons and Share in a 300 dp tall summary. These tests cover shared components. They do not open every sheet or measure pixel-level clipping.

Started from [Batch 11](https://github.com/Nrajesh0/potatomath/tree/48378fc). Reviewed shared navigation and selectors, Settings, result actions and scrolling. Also inspected the sign-in form, onboarding steps, conflict dialog and the separate private Rivals container. These already provide scrolling in their primary content. The shared result test does not exercise a live Rivals match.

## Findings from source

| ID | Severity | What could go wrong | Change |
| --- | --- | --- | --- |
| UI1 | P2 | The floating dock measured tabs in sequence. An expanded label could consume space needed by the last tab. The selected state was visual. The side rail had no overflow handling. | Reserve width for all five destinations. Use icons with accessible names on narrow layouts and at larger font sizes. Expose tab roles and selection, avoid repeating the selected label and allow the rail to scroll. |
| UI2 | P2 | Shared selectors used 38 dp slots, clipped long options and conveyed selection through styling. This affected the Store, sign-in, training, Stats and other screens. | Measure the labels, provide at least 48 dp per option and scroll horizontally when needed. Bring the current selection into the row's viewport without moving the surrounding page. Expose the selection to accessibility services. |
| UI3 | P2 | Five Settings sheets lacked scrolling. Sound previews and account buttons could crowd each other. A long setting value could squeeze out the setting name. | Scroll theme, accent, sound, goal and developer-code sheets. Let preview actions wrap, stack account actions at large scales and show values under their labels. |
| UI4 | P2 | Setting labels were separate from their switches. The reminder time competed for space and picker checkmarks repeated the word “Selected”. | Make the whole labelled switch row actionable. Keep Change time independent. Use radio-button semantics on picker options and make checkmarks decorative. |
| UI5 | P2 | The shared result footer constrained two one-line actions and optional sharing to one row. Larger labels could be shortened and a pinned footer leaves less room for results on short screens. | Allow wrapping, stack actions below 360 dp or above 1.2 font scale and scroll them with results in those cases or below 400 dp height. Keep pinned actions on larger layouts at standard text sizes. |

## Comparison and remaining checks

The [Android Compose accessibility codelab](https://developer.android.com/codelabs/jetpack-compose-accessibility) uses one action for a labelled toggle. [Android's component guidance](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) recommends 48 dp touch targets. The layout breakpoints here are Potato Math design choices.

Before release, check actual TalkBack announcements and traversal, keyboard and Switch Access navigation, contrast across themes, gestures and three-button system bars, landscape and split screen, tablet rail reachability, developer keyboard entry and the full Rivals finish and rematch flow on two devices. Verify that people discover horizontally scrolling options and recognize compact icons. Automated semantics checks cannot establish visual contrast, speech quality or usability across every screen.
