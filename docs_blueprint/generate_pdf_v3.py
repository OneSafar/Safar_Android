import base64, os, subprocess

D = "/Users/shashankkumar/Documents/SAFAR_PARENT/Safar_Android_v4/docs_blueprint"
OUT = "/Users/shashankkumar/Documents/SAFAR_PARENT/Safar_Android_v4/Safar_Vocabulary_Visual_Blueprint.pdf"
HTML = os.path.join(D, "blueprint.html")

def b64(f):
    with open(os.path.join(D, f), "rb") as fh:
        return "data:image/jpeg;base64," + base64.b64encode(fh.read()).decode()

img1 = b64("screen_home_shabd.jpg")
img2 = b64("screen_swipe_feed.jpg")
img3 = b64("screen_subtabs_streak.jpg")
img4 = b64("mockup_notification_widget.jpg")

html = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<title>Safar Shabd — Vocabulary Feature Visual Blueprint</title>
<style>
@page {{ size: A4 portrait; margin: 9mm 11mm 11mm 11mm; }}
*{{ box-sizing:border-box; margin:0; padding:0; }}
body {{
  font-family: -apple-system, 'Segoe UI', Roboto, sans-serif;
  color:#1E293B; background:#fff;
  font-size:12.5px; line-height:1.45;
  -webkit-print-color-adjust:exact !important;
  print-color-adjust:exact !important;
}}
.page {{ page-break-after:always; display:flex; flex-direction:column; justify-content:space-between; padding-bottom:4px; }}
.page:last-child {{ page-break-after:avoid; }}

/* ── Top bar ── */
.brand-bar {{
  display:flex; justify-content:space-between; align-items:center;
  border-bottom:2px solid #F1F5F9; padding-bottom:6px; margin-bottom:10px;
}}
.logo-badge {{
  background:linear-gradient(135deg,#1FE0BA,#0D9488);
  color:#0F172A; font-weight:800; font-size:13px;
  padding:3px 9px; border-radius:7px; letter-spacing:.5px;
}}
.logo-title {{ font-size:13.5px; font-weight:700; color:#0F172A; margin-left:8px; }}
.doc-tag {{
  background:#F0FDFA; color:#0D9488; font-weight:700;
  font-size:10.5px; padding:3px 9px; border-radius:20px; border:1px solid #CCFBF1;
}}

/* ── Typography ── */
h2 {{ font-size:16px; font-weight:800; color:#0F172A; margin-bottom:3px; letter-spacing:-.3px; }}
.sub {{ font-size:11.5px; color:#64748B; margin-bottom:10px; }}

/* ── Cover hero ── */
.hero {{
  background:linear-gradient(135deg,#131316 0%,#1E1B2D 100%);
  border-radius:14px; padding:20px 22px; margin-bottom:14px;
  border-left:5px solid #1FE0BA;
}}
.hero h1 {{ color:#fff; font-size:22px; font-weight:800; margin-bottom:6px; }}
.hero p {{ color:#CBD5E1; font-size:12.5px; max-width:95%; line-height:1.5; }}
.pills {{ display:flex; gap:7px; margin-top:12px; flex-wrap:wrap; }}
.pill {{
  background:rgba(255,255,255,.1); border:1px solid rgba(255,255,255,.18);
  color:#F8FAFC; font-size:10px; font-weight:600; padding:3px 9px; border-radius:14px;
}}
.pill.teal {{ background:rgba(31,224,186,.15); border-color:#1FE0BA; color:#1FE0BA; }}
.pill.purple {{ background:rgba(124,90,217,.2); border-color:#7C5AD9; color:#C4B5FD; }}

/* ── Grid cards ── */
.g2 {{ display:grid; grid-template-columns:1fr 1fr; gap:10px; margin-bottom:10px; }}
.g3 {{ display:grid; grid-template-columns:1fr 1fr 1fr; gap:9px; margin-bottom:10px; }}
.card {{
  background:#fff; border:1px solid #E2E8F0;
  border-radius:11px; padding:12px;
}}
.ci {{ display:flex; align-items:center; gap:7px; margin-bottom:5px; }}
.icon {{
  width:26px; height:26px; border-radius:7px;
  display:flex; align-items:center; justify-content:center; font-size:13px;
}}
.t {{ background:#F0FDFA; }} .p {{ background:#FAF5FF; }}
.a {{ background:#FFFBEB; }} .b {{ background:#EFF6FF; }}
.ct {{ font-size:12.5px; font-weight:700; color:#0F172A; }}
.cb {{ font-size:11.5px; color:#475569; line-height:1.4; }}
code {{ background:#F1F5F9; padding:1px 4px; border-radius:4px; font-size:10.5px; color:#334155; }}

/* ── Token table ── */
.tt {{ width:100%; border-collapse:collapse; font-size:11px; margin-top:5px; }}
.tt th {{ background:#F8FAFC; color:#475569; font-weight:700; text-align:left; padding:5px 7px; border-bottom:2px solid #E2E8F0; }}
.tt td {{ padding:5px 7px; border-bottom:1px solid #E2E8F0; color:#334155; }}
.swatch {{ display:inline-block; width:11px; height:11px; border-radius:3px; margin-right:4px; vertical-align:middle; border:1px solid rgba(0,0,0,.12); }}

/* ── Showcase layout ── */
.show {{ display:grid; grid-template-columns:260px 1fr; gap:14px; align-items:start; }}
.phone {{
  background:#131316; border-radius:16px; padding:5px;
  box-shadow:0 12px 25px -5px rgba(0,0,0,.35);
}}
.phone img {{ width:100%; border-radius:12px; display:block; }}
.calls {{ display:flex; flex-direction:column; gap:9px; }}
.ci2 {{
  background:#F8FAFC; border:1px solid #E2E8F0;
  border-left:4px solid #1FE0BA; border-radius:9px; padding:9px 11px;
}}
.ci2.p {{ border-left-color:#7C5AD9; background:#FAF5FF; border-color:#EDE9FE; }}
.ci2.a {{ border-left-color:#F59E0B; background:#FFFBEB; border-color:#FEF3C7; }}
.ci2.b {{ border-left-color:#3B82F6; background:#EFF6FF; border-color:#DBEAFE; }}
.badge {{
  display:inline-block; background:#0D9488; color:#fff;
  font-size:9px; font-weight:800; padding:1px 6px;
  border-radius:9px; margin-bottom:3px; text-transform:uppercase; letter-spacing:.4px;
}}
.badge.p {{ background:#7C5AD9; }} .badge.a {{ background:#D97706; }} .badge.b {{ background:#2563EB; }}
.cname {{ font-size:12px; font-weight:700; color:#0F172A; margin-bottom:2px; }}
.ctext {{ font-size:11px; color:#475569; line-height:1.38; }}
.hname {{ background:#FEF3C7; color:#92400E; font-weight:700; padding:1px 4px; border-radius:4px; }}

/* ── Formula ── */
.fbox {{
  background:#F8FAFC; border:2px dashed #CBD5E1;
  border-radius:12px; padding:13px; margin-bottom:12px;
}}
.fbar {{ display:flex; height:32px; border-radius:8px; overflow:hidden; margin:9px 0 7px; }}
.b60 {{ width:60%; background:linear-gradient(135deg,#0D9488,#14B8A6); color:#fff; display:flex; align-items:center; justify-content:center; font-weight:700; font-size:11px; }}
.b30 {{ width:30%; background:linear-gradient(135deg,#7C5AD9,#6366F1); color:#fff; display:flex; align-items:center; justify-content:center; font-weight:700; font-size:11px; }}
.b10 {{ width:10%; background:linear-gradient(135deg,#EC4899,#DB2777); color:#fff; display:flex; align-items:center; justify-content:center; font-weight:700; font-size:10px; }}

/* ── Roadmap table ── */
.rt {{ width:100%; border-collapse:collapse; font-size:11px; margin-top:5px; }}
.rt th {{ background:#F1F5F9; color:#334155; font-weight:700; text-align:left; padding:7px 8px; border-bottom:2px solid #E2E8F0; }}
.rt td {{ padding:7px 8px; border-bottom:1px solid #E2E8F0; color:#475569; }}
.rt tr:nth-child(even) {{ background:#F8FAFC; }}
.sb {{ display:inline-block; padding:2px 7px; border-radius:9px; font-size:9.5px; font-weight:700; }}
.sr {{ background:#DCFCE7; color:#15803D; }}
.sb2 {{ background:#EFF6FF; color:#1D4ED8; }}
.sn {{ background:#FEF3C7; color:#B45309; }}

/* ── Dark annotation strip ── */
.dark-strip {{
  background:#0F172A; border-radius:12px; padding:12px 14px;
  margin-bottom:10px; border-left:4px solid #1FE0BA;
}}
.dark-strip h3 {{ color:#E7EBEF; font-size:13px; font-weight:700; margin-bottom:5px; }}
.dark-strip p {{ color:#8996A9; font-size:11.5px; line-height:1.4; }}
.dark-strip code {{ background:#272C35; color:#1FE0BA; padding:1px 5px; border-radius:3px; font-size:10.5px; }}

/* ── Footer ── */
.foot {{
  border-top:1px solid #E2E8F0; padding-top:5px; margin-top:6px;
  display:flex; justify-content:space-between; align-items:center;
  font-size:9.5px; color:#94A3B8;
}}
</style>
</head>
<body>

<!-- ══════════ PAGE 1: COVER & DESIGN SYSTEM ANALYSIS ══════════ -->
<div class="page">
<div>
  <div class="brand-bar">
    <div style="display:flex;align-items:center;">
      <span class="logo-badge">SAFAR</span>
      <span class="logo-title">Shabd (शब्द) — Vocabulary Feature Blueprint</span>
    </div>
    <span class="doc-tag">Exact Codebase Design Match</span>
  </div>

  <div class="hero">
    <h1>Built to Look Native Inside Safar</h1>
    <p>Every screen was designed by reading the actual source code — the same color tokens, the same glass patterns, the same font families, the same card layouts used across Ekagra, Nishtha, and Dhyan.</p>
    <div class="pills">
      <span class="pill teal">HomeFrostedToolsCard pattern</span>
      <span class="pill teal">SafarDrawerScaffold top bar</span>
      <span class="pill purple">EB Garamond + Hanken Grotesk</span>
      <span class="pill purple">NishthaScreen sub-tab pattern</span>
      <span class="pill">BgDark #131316 Obsidian</span>
      <span class="pill">BrandTeal #1FE0BA active states</span>
    </div>
  </div>

  <h2>Design Tokens Extracted from Source Code</h2>
  <p class="sub">These are the exact values from Color.kt, Typography.kt, GlassPalette.kt and RoyalPurplePalette.kt.</p>

  <div class="g2">
    <div class="card">
      <div class="ci"><div class="icon t">🎨</div><span class="ct">Colors (Color.kt)</span></div>
      <div class="cb">
        <table class="tt">
          <tr><td><span class="swatch" style="background:#131316"></span><strong>BgDark</strong></td><td><code>#131316</code> — Obsidian canvas</td></tr>
          <tr><td><span class="swatch" style="background:#181B20"></span><strong>SafarSurfaceDark</strong></td><td><code>#181B20</code> — Card surface</td></tr>
          <tr><td><span class="swatch" style="background:#1FE0BA"></span><strong>BrandTeal</strong></td><td><code>#1FE0BA</code> — Active accent</td></tr>
          <tr><td><span class="swatch" style="background:#512395"></span><strong>RoyalPurple</strong></td><td><code>#512395</code> — Primary CTAs</td></tr>
          <tr><td><span class="swatch" style="background:#D4C4FF"></span><strong>RoyalPurpleDark</strong></td><td><code>#D4C4FF</code> — Dark mode primary</td></tr>
          <tr><td><span class="swatch" style="background:#272C35"></span><strong>DividerDark</strong></td><td><code>#272C35</code> — Separators</td></tr>
          <tr><td><span class="swatch" style="background:#E7EBEF"></span><strong>BrandMint</strong></td><td><code>#E7EBEF</code> — Primary text dark</td></tr>
          <tr><td><span class="swatch" style="background:#8996A9"></span><strong>SafarSecondary</strong></td><td><code>#8996A9</code> — Muted text</td></tr>
        </table>
      </div>
    </div>
    <div class="card">
      <div class="ci"><div class="icon p">🏛️</div><span class="ct">Typography (Typography.kt)</span></div>
      <div class="cb">
        <table class="tt">
          <tr><th>Role</th><th>Font</th><th>Usage</th></tr>
          <tr><td><strong>displaySmall–Large</strong></td><td>EB Garamond Bold</td><td>Hero words (RESILIENCE, EPHEMERAL)</td></tr>
          <tr><td><strong>headlineMedium</strong></td><td>Hanken Grotesk SemiBold 28sp</td><td>Section headers</td></tr>
          <tr><td><strong>titleLarge</strong></td><td>Hanken Grotesk SemiBold 22sp</td><td>Top bar title "Shabd • शब्द"</td></tr>
          <tr><td><strong>bodyLarge</strong></td><td>Hanken Grotesk Normal 16sp</td><td>Definitions</td></tr>
          <tr><td><strong>bodySmall</strong></td><td>Hanken Grotesk Normal 12sp</td><td>Muted sub-text</td></tr>
          <tr><td><strong>labelLarge</strong></td><td>Hanken Grotesk Medium 14sp</td><td>Buttons, pills</td></tr>
          <tr><td><strong>Tool labels</strong></td><td>Hanken Grotesk Medium 11sp</td><td>Below module icons</td></tr>
        </table>
      </div>
      <div class="cb" style="margin-top:7px;">
        <strong>Glass Panel Recipe (HomeFrostedToolsCard):</strong><br>
        <code>bg: #14171E @ 62% opacity</code> + blur backdrop 16dp + 20dp rounded corners + 1dp gradient border (white 22% → white 4%)<br>
        <strong>Tool cards:</strong> 1:1 aspect ratio, 18dp rounded, full-bleed image + 11sp label below.
      </div>
    </div>
  </div>

  <div class="dark-strip">
    <h3>How the new "Shabd" module fits into the existing home screen</h3>
    <p>The <code>toolCards</code> list in <code>HomeScreen.kt</code> will gain one new entry: <code>ToolCard(R.string.module_shabd, R.drawable.tool_shabd, Routes.SHABD)</code>. This places a Shabd tile in the existing 4-column grid automatically — no layout rework needed. Below the tools card, a new <code>HomeFrostedToolsCard</code>-style section renders today's featured word pulled from <code>VocabularyRepository</code>.</p>
  </div>
</div>
<div class="foot">
  <span>Safar — Shabd (शब्द) Vocabulary Feature • Visual Blueprint v3.0</span>
  <span>Page 1 of 5</span>
</div>
</div>

<!-- ══════════ PAGE 2: SCREEN 1 — HOME DASHBOARD ══════════ -->
<div class="page">
<div>
  <div class="brand-bar">
    <div style="display:flex;align-items:center;">
      <span class="logo-badge">SCREEN 1</span>
      <span class="logo-title">Home Dashboard — Shabd integrated into existing tool grid</span>
    </div>
    <span class="doc-tag">HomeScreen.kt + HomeFrostedToolsCard</span>
  </div>

  <h2>The Home Screen with Shabd Tile & Daily Word Card</h2>
  <p class="sub">Exactly as it would render using the existing <code>HomeFrostedToolsCard</code> glass pattern and <code>ToolImageCard</code> grid.</p>

  <div class="show">
    <div class="phone"><img src="{img1}" alt="Home Screen with Shabd"></div>
    <div class="calls">
      <div class="ci2">
        <span class="badge">Top Bar</span>
        <div class="cname">SafarDrawerScaffold Top App Bar</div>
        <div class="ctext">The standard Safar bar: hamburger ≡ icon opens the existing side drawer. "Safar" branding center. Right-side action row: video playlist button + notification bell with red unread badge. Exactly matches <code>SafarDrawerScaffold.kt</code>.</div>
      </div>
      <div class="ci2 p">
        <span class="badge p">Tool Grid</span>
        <div class="cname">HomeFrostedToolsCard — "Your tools" section</div>
        <div class="ctext">The existing frosted glass card (<code>#14171E @ 62%</code> + blur + gradient border). The 4-column icon grid now shows a new <strong>Shabd</strong> tile with a glowing neon teal <code>#1FE0BA</code> border to signal it is new. Labels at 11sp Medium below each square tile — same as all other modules.</div>
      </div>
      <div class="ci2">
        <span class="badge">Word Card</span>
        <div class="cname">Shabd • शब्द — Daily Word Section</div>
        <div class="ctext">A second frosted glass section below the tool grid:
          <ul style="margin:4px 0 0 14px;line-height:1.35;">
            <li>Eyebrow: "SHABD • शब्द" in <code>#1FE0BA</code> teal uppercase 11sp</li>
            <li>Hero word "EPHEMERAL" in EB Garamond Bold 36sp</li>
            <li>Phonetic teal pill + <code>[NOUN]</code> chip</li>
            <li>Definition in Hanken Grotesk 14sp <code>#E7EBEF</code></li>
            <li>Action row: speaker + heart + "Swipe to learn →" ghost button</li>
          </ul>
        </div>
      </div>
      <div class="ci2 a">
        <span class="badge a">Entry Point</span>
        <div class="cname">Tap → Full Shabd Swipe Feed</div>
        <div class="ctext">Tapping the word card or "Swipe to learn →" navigates to <code>Routes.SHABD</code> with a smooth shared element transition — matching the same animation used for Ekagra and Nishtha.</div>
      </div>
    </div>
  </div>
</div>
<div class="foot">
  <span>Safar — Shabd (शब्द) Vocabulary Feature • Visual Blueprint v3.0</span>
  <span>Page 2 of 5</span>
</div>
</div>

<!-- ══════════ PAGE 3: SCREEN 2 — SWIPE FEED ══════════ -->
<div class="page">
<div>
  <div class="brand-bar">
    <div style="display:flex;align-items:center;">
      <span class="logo-badge">SCREEN 2</span>
      <span class="logo-title">Shabd Swipe Feed — Full-screen vocabulary card</span>
    </div>
    <span class="doc-tag">SafarDrawerScaffold + HomeFrostedToolsCard pattern</span>
  </div>

  <h2>The Core Swipe Experience — Native Safar Feel</h2>
  <p class="sub">Same top bar scaffold as every other module. Same glass card recipe as the home tools panel. Everything looks like it was always there.</p>

  <div class="show">
    <div class="phone"><img src="{img2}" alt="Swipe Feed Screen"></div>
    <div class="calls">
      <div class="ci2">
        <span class="badge">Top Bar</span>
        <div class="cname">← Back arrow + "Shabd • शब्द" title + 🔥 Streak</div>
        <div class="ctext">Uses the standard <code>SafarDrawerScaffold</code> with <code>navigationIcon = Icons.AutoMirrored.Filled.ArrowBack</code>. Title "Shabd • शब्द" in Hanken Grotesk SemiBold 22sp (titleLarge). Streak pill "🔥 12" in amber <code>#FBBF24</code> on the right — same design as <code>StreaksPalette.Primary</code> in <code>StreaksScreen.kt</code>.</div>
      </div>
      <div class="ci2 p">
        <span class="badge p">Word Card</span>
        <div class="cname">Frosted Glass Card with Violet Rim — SafarGlassPalette.Violet #7C5AD9</div>
        <div class="ctext">Same glass recipe as <code>HomeFrostedToolsCard</code>:
          <ul style="margin:4px 0 0 14px;line-height:1.35;">
            <li>Eyebrow: "COMPETITIVE EXAMS" teal uppercase 11sp tracking</li>
            <li><strong>RESILIENCE</strong> in EB Garamond displaySmall 36sp — white <code>#E7EBEF</code></li>
            <li>Teal phonetic pill <code>/rɪˈzɪl.jəns/</code> + <code>[NOUN]</code> chip</li>
            <li>Divider line <code>#272C35</code></li>
            <li>Definition Hanken Grotesk bodyLarge 15sp</li>
          </ul>
        </div>
      </div>
      <div class="ci2 a">
        <span class="badge a">Example Card</span>
        <div class="cname">Personalized Amber Memory Card — same pattern as Nishtha journal</div>
        <div class="ctext">Amber tinted surface (<code>#FBBF24</code> at 12% opacity) with left amber border — same visual language as the Nishtha warning/highlight cards. Italic serif example: <em>"Even during tough mocks, <span class="hname">Shashank</span> showed remarkable resilience."</em></div>
      </div>
      <div class="ci2">
        <span class="badge">Dock</span>
        <div class="cname">Floating Bottom Glass Dock — heart | volume | share</div>
        <div class="ctext">Pill-shaped frosted glass dock at bottom. Heart icon (outline → filled teal on favorite). Volume/speaker icon. Share icon. All in <code>#8996A9</code> SafarSecondary tint — same icon styling as the rest of the app. Swipe hint text at footer: "Swipe up for next word ↑" in <code>#5C6678</code>.</div>
      </div>
    </div>
  </div>
</div>
<div class="foot">
  <span>Safar — Shabd (शब्द) Vocabulary Feature • Visual Blueprint v3.0</span>
  <span>Page 3 of 5</span>
</div>
</div>

<!-- ══════════ PAGE 4: SCREEN 3 — NISHTHA-STYLE SUBTAB ══════════ -->
<div class="page">
<div>
  <div class="brand-bar">
    <div style="display:flex;align-items:center;">
      <span class="logo-badge">SCREEN 3</span>
      <span class="logo-title">Shabd Stats & Word List — NishthaScreen sub-tab pattern</span>
    </div>
    <span class="doc-tag">NishthaScreen.kt tab pattern + StreaksScreen.kt stat cards</span>
  </div>

  <h2>Vocabulary Tracker — Familiar Nishtha Look & Feel</h2>
  <p class="sub">Uses the identical <code>NishthaScreen</code> bottom tab bar and <code>StreaksScreen</code> stat card layout, so students instantly know how to navigate it.</p>

  <div class="show">
    <div class="phone"><img src="{img3}" alt="Subtabs Screen"></div>
    <div class="calls">
      <div class="ci2">
        <span class="badge">Tab Bar</span>
        <div class="cname">NishthaScreen tab pattern — CHECK-IN | WORDS | FAVORITES | STREAKS</div>
        <div class="ctext">Same <code>NishthaTab</code> enum pattern — icon above, label below. Active tab "WORDS" in <code>#1FE0BA</code> teal. Inactive tabs in <code>#8996A9</code> muted. Thin border <code>#272C35</code> above the bar. Each tab swaps between sub-screens using the same <code>AnimatedContent</code> pattern as Nishtha.</div>
      </div>
      <div class="ci2 p">
        <span class="badge p">Stats Row</span>
        <div class="cname">3-Column Stat Cards — StreaksScreen.kt pattern</div>
        <div class="ctext">
          <ul style="margin:2px 0 0 14px;line-height:1.35;">
            <li>🔥 <strong>12</strong> — "Day Streak" in amber <code>#FBBF24</code> (<code>StreaksPalette.Primary</code>)</li>
            <li>📖 <strong>47</strong> — "Words Learned" in teal <code>#1FE0BA</code></li>
            <li>❤️ <strong>8</strong> — "Favorites Saved" in purple <code>#D4C4FF</code></li>
          </ul>
          Each card is a surface <code>#1E2128</code> (SurfaceElevated1Dark) with 12dp corners — exact same as <code>StreaksScreen</code> stat cards.
        </div>
      </div>
      <div class="ci2 a">
        <span class="badge a">Word List</span>
        <div class="cname">"Today's Words" LazyColumn — word row cards</div>
        <div class="ctext">Each row is a surface card <code>#1E2128</code>:
          <ul style="margin:4px 0 0 14px;line-height:1.35;">
            <li>Left: status dot — teal (unread), amber (read), grey (learned)</li>
            <li>Center: word in Hanken 15sp Bold <code>#E7EBEF</code> + definition snippet 12sp <code>#8996A9</code></li>
            <li>Right: heart icon <code>#8996A9</code> outline → teal filled when favorited</li>
          </ul>
        </div>
      </div>
      <div class="ci2">
        <span class="badge">CTA</span>
        <div class="cname">"Start Swiping →" FAB Button — RoyalPurple #512395</div>
        <div class="ctext">Full-width pill button with <code>RoyalPurple</code> background and white text at 14sp SemiBold + ArrowForward icon — exact clone of the primary CTA button used in <code>SafarWelcomeDialog</code> and <code>CheckInScreen</code>.</div>
      </div>
    </div>
  </div>
</div>
<div class="foot">
  <span>Safar — Shabd (शब्द) Vocabulary Feature • Visual Blueprint v3.0</span>
  <span>Page 4 of 5</span>
</div>
</div>

<!-- ══════════ PAGE 5: FORMULA + ROADMAP ══════════ -->
<div class="page">
<div>
  <div class="brand-bar">
    <div style="display:flex;align-items:center;">
      <span class="logo-badge">ENGINE & PLAN</span>
      <span class="logo-title">Smart Memory Formula & Implementation Roadmap</span>
    </div>
    <span class="doc-tag">Architecture Decisions</span>
  </div>

  <h2>The 60/40 Memory Engine — Plain English</h2>
  <p class="sub">How Safar ensures words stick in long-term memory — no flashcard drills, no quizzes, just ambient reinforcement.</p>

  <div class="fbox">
    <div style="font-weight:700;color:#0F172A;font-size:12px;">Every 10 words the student swipes through:</div>
    <div class="fbar">
      <div class="b60">60% Brand New Words (6 Words)</div>
      <div class="b30">30% Memory Reviews (3 Words)</div>
      <div class="b10">10%♥</div>
    </div>
    <div class="g3" style="margin-bottom:0;">
      <div style="font-size:11px;color:#475569;"><strong style="color:#0D9488;">60% New:</strong> Fresh words matching the student's chosen topic (Exams, Career, etc.). Keeps the feed exciting.</div>
      <div style="font-size:11px;color:#475569;"><strong style="color:#7C5AD9;">30% Resurfaced:</strong> Words seen days ago — served back right before they would be forgotten. Science-backed retention.</div>
      <div style="font-size:11px;color:#DB2777;"><strong style="color:#DB2777;">10% Favorites:</strong> 1 bookmarked word injected every 10th slot. Celebrates words the student loves.</div>
    </div>
  </div>

  <h2 style="margin-bottom:3px;">5-Phase Implementation Roadmap</h2>
  <table class="rt">
    <thead><tr><th>Phase</th><th>What Gets Built</th><th>Files Created</th><th>Time</th><th>Status</th></tr></thead>
    <tbody>
      <tr><td><strong>1 — Vault</strong></td><td>VocabularyDatabase, 4 Room entities, Hilt module</td><td><code>VocabularyDatabase.kt</code>, <code>VocabularyModule.kt</code></td><td>2–3 d</td><td><span class="sb sr">Architected</span></td></tr>
      <tr><td><strong>2 — Engine</strong></td><td>60/40 use case, streak calculator, name insertion</td><td><code>GetRecommendedWordsUseCase.kt</code></td><td>2 d</td><td><span class="sb sr">Architected</span></td></tr>
      <tr><td><strong>3 — Swipe UI</strong></td><td>VocabularyFeedScreen, VerticalPager, TTS audio</td><td><code>VocabularyFeedScreen.kt</code>, <code>VocabularyViewModel.kt</code></td><td>3–4 d</td><td><span class="sb sb2">Build now</span></td></tr>
      <tr><td><strong>4 — Notifications</strong></td><td>VocabularyReminderScheduler, 4 BroadcastReceiver actions</td><td><code>VocabularyReminderReceiver.kt</code>, <code>VocabularyReminderScheduler.kt</code></td><td>2 d</td><td><span class="sb sn">Queued</span></td></tr>
      <tr><td><strong>5 — Widget</strong></td><td>VocabularyWidgetProvider, widget XML layout</td><td><code>VocabularyWidgetProvider.kt</code>, <code>widget_shabd.xml</code></td><td>2 d</td><td><span class="sb sn">Queued</span></td></tr>
    </tbody>
  </table>

  <div class="card" style="margin-top:10px;background:#FFFBEB;border:1px solid #FDE68A;">
    <div class="ct" style="color:#92400E;margin-bottom:3px;">📋 To begin Phase 3 we need from the content team:</div>
    <div class="cb" style="color:#78350F;">
      1. <strong>Word Spreadsheet</strong> (500–2,000 words): columns <code>word</code>, <code>part_of_speech</code>, <code>phonetic</code>, <code>definition</code>, <code>example_with_*name*</code>, <code>category</code>, <code>difficulty_1_to_5</code>.<br>
      2. <strong>Notification schedule approval</strong>: confirm default delivery times or if users should customise their own slots.
    </div>
  </div>
</div>
<div class="foot">
  <span>Safar — Shabd (शब्द) Vocabulary Feature • Visual Blueprint v3.0</span>
  <span>Page 5 of 5</span>
</div>
</div>

</body>
</html>"""

with open(HTML, "w", encoding="utf-8") as f:
    f.write(html)

print("HTML written. Converting to PDF...")
res = subprocess.run([
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "--headless", "--disable-gpu", "--no-pdf-header-footer",
    f"--print-to-pdf={OUT}", HTML
], capture_output=True, text=True)

if os.path.exists(OUT):
    print(f"SUCCESS: {OUT} ({os.path.getsize(OUT)/1024:.0f} KB)")
else:
    print("FAILED:", res.stderr[:500])
