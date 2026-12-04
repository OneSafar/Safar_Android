import base64
import os
import subprocess

blueprint_dir = "/Users/shashankkumar/Documents/SAFAR_PARENT/Safar_Android_v4/docs_blueprint"
output_pdf = "/Users/shashankkumar/Documents/SAFAR_PARENT/Safar_Android_v4/Safar_Vocabulary_Visual_Blueprint.pdf"
html_path = os.path.join(blueprint_dir, "blueprint.html")

def img_to_b64(filename):
    path = os.path.join(blueprint_dir, filename)
    with open(path, "rb") as f:
        return "data:image/jpeg;base64," + base64.b64encode(f.read()).decode('utf-8')

print("Encoding brand-authentic mockups...")
img_home = img_to_b64("safar_home_dashboard.jpg")
img_swipe = img_to_b64("safar_vocab_swipe_card.jpg")
img_topic = img_to_b64("mockup_topic_selector.jpg")
img_notif_widget = img_to_b64("mockup_notification_widget.jpg")

print("Generating 6-page HTML blueprint matching Safar design system...")
html_content = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<title>Safar Vocabulary & Word of the Day - Visual Blueprint</title>
<style>
  @import url('https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&family=Playfair+Display:ital,wght@0,600;0,700;1,600&display=swap');

  @page {{
    size: A4 portrait;
    margin: 9mm 11mm 11mm 11mm;
  }}

  * {{
    box-sizing: border-box;
    margin: 0;
    padding: 0;
  }}

  body {{
    font-family: 'Plus Jakarta Sans', -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    color: #1E293B;
    background-color: #FFFFFF;
    line-height: 1.45;
    font-size: 12.5px;
    -webkit-print-color-adjust: exact !important;
    print-color-adjust: exact !important;
  }}

  .page {{
    page-break-after: always;
    height: 100%;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding-bottom: 4px;
    position: relative;
  }}

  .page:last-child {{
    page-break-after: avoid;
  }}

  /* Brand Top Bar */
  .brand-bar {{
    display: flex;
    justify-content: space-between;
    align-items: center;
    border-bottom: 2px solid #F1F5F9;
    padding-bottom: 6px;
    margin-bottom: 10px;
  }}

  .logo-group {{
    display: flex;
    align-items: center;
    gap: 8px;
  }}

  .logo-badge {{
    background: linear-gradient(135deg, #1FE0BA, #0D9488);
    color: #0F172A;
    font-weight: 800;
    font-size: 13px;
    padding: 3px 9px;
    border-radius: 7px;
    letter-spacing: 0.5px;
  }}

  .logo-title {{
    font-size: 13.5px;
    font-weight: 700;
    color: #0F172A;
  }}

  .doc-tag {{
    background-color: #F0FDFA;
    color: #0D9488;
    font-weight: 700;
    font-size: 10.5px;
    padding: 3px 9px;
    border-radius: 20px;
    border: 1px solid #CCFBF1;
  }}

  /* Page Footer */
  .page-footer {{
    border-top: 1px solid #E2E8F0;
    padding-top: 5px;
    margin-top: 6px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 9.5px;
    color: #94A3B8;
  }}

  /* Headings */
  h1 {{
    font-size: 22px;
    font-weight: 800;
    color: #0F172A;
    letter-spacing: -0.5px;
    margin-bottom: 4px;
  }}

  h2 {{
    font-size: 16.5px;
    font-weight: 700;
    color: #0F172A;
    letter-spacing: -0.3px;
    margin-bottom: 3px;
  }}

  .subheading {{
    font-size: 12px;
    color: #64748B;
    margin-bottom: 10px;
  }}

  /* Cover Banner */
  .hero-banner {{
    background: linear-gradient(135deg, #131316 0%, #1E1B2D 100%);
    color: #FFFFFF;
    border-radius: 14px;
    padding: 20px 20px;
    margin-bottom: 14px;
    border-left: 5px solid #1FE0BA;
    box-shadow: 0 10px 25px -5px rgba(15, 23, 42, 0.2);
  }}

  .hero-banner h1 {{
    color: #FFFFFF;
    font-size: 23px;
    margin-bottom: 6px;
  }}

  .hero-banner p {{
    color: #CBD5E1;
    font-size: 13px;
    max-width: 95%;
    line-height: 1.45;
  }}

  .pill-row {{
    display: flex;
    gap: 7px;
    margin-top: 12px;
    flex-wrap: wrap;
  }}

  .hero-pill {{
    background: rgba(255, 255, 255, 0.1);
    border: 1px solid rgba(255, 255, 255, 0.18);
    color: #F8FAFC;
    font-size: 10.5px;
    font-weight: 600;
    padding: 3px 10px;
    border-radius: 16px;
  }}

  .hero-pill.teal {{
    background: rgba(31, 224, 186, 0.15);
    border-color: #1FE0BA;
    color: #1FE0BA;
  }}

  /* Grid layouts */
  .grid-2 {{
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 10px;
    margin-bottom: 10px;
  }}

  .grid-3 {{
    display: grid;
    grid-template-columns: 1fr 1fr 1fr;
    gap: 8px;
    margin-bottom: 10px;
  }}

  .card {{
    background: #FFFFFF;
    border: 1px solid #E2E8F0;
    border-radius: 11px;
    padding: 12px;
    box-shadow: 0 2px 4px rgba(0, 0, 0, 0.02);
  }}

  .card-header {{
    display: flex;
    align-items: center;
    gap: 7px;
    margin-bottom: 5px;
  }}

  .card-icon {{
    width: 26px;
    height: 26px;
    border-radius: 7px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 13px;
  }}

  .icon-teal {{ background: #F0FDFA; color: #0D9488; }}
  .icon-purple {{ background: #FAF5FF; color: #7C5AD9; }}
  .icon-amber {{ background: #FFFBEB; color: #D97706; }}
  .icon-blue {{ background: #EFF6FF; color: #2563EB; }}

  .card-title {{
    font-size: 12.5px;
    font-weight: 700;
    color: #0F172A;
  }}

  .card-body {{
    font-size: 11.5px;
    color: #475569;
    line-height: 1.4;
  }}

  /* Design Tokens Table */
  .token-table {{
    width: 100%;
    border-collapse: collapse;
    margin-top: 6px;
    font-size: 11px;
  }}

  .token-table th {{
    background: #F8FAFC;
    color: #475569;
    font-weight: 700;
    text-align: left;
    padding: 6px 8px;
    border-bottom: 2px solid #E2E8F0;
  }}

  .token-table td {{
    padding: 6px 8px;
    border-bottom: 1px solid #E2E8F0;
    color: #334155;
  }}

  .color-swatch {{
    display: inline-block;
    width: 12px;
    height: 12px;
    border-radius: 3px;
    margin-right: 5px;
    vertical-align: middle;
    border: 1px solid rgba(0,0,0,0.15);
  }}

  /* Visual Showcase Container (Mockup + Labels) */
  .showcase-layout {{
    display: grid;
    grid-template-columns: 275px 1fr;
    gap: 14px;
    align-items: start;
    margin-top: 4px;
  }}

  .mockup-frame {{
    background: #131316;
    border-radius: 16px;
    padding: 5px;
    box-shadow: 0 12px 25px -5px rgba(15, 23, 42, 0.3);
    text-align: center;
  }}

  .mockup-img {{
    width: 100%;
    height: auto;
    border-radius: 12px;
    display: block;
    object-fit: cover;
  }}

  .callouts-list {{
    display: flex;
    flex-direction: column;
    gap: 9px;
  }}

  .callout-item {{
    background: #F8FAFC;
    border: 1px solid #E2E8F0;
    border-left: 4px solid #1FE0BA;
    border-radius: 9px;
    padding: 9px 11px;
  }}

  .callout-item.purple {{ border-left-color: #7C5AD9; }}
  .callout-item.amber {{ border-left-color: #F59E0B; }}
  .callout-item.blue {{ border-left-color: #3B82F6; }}

  .callout-badge {{
    display: inline-block;
    background: #0D9488;
    color: #FFFFFF;
    font-size: 9.5px;
    font-weight: 800;
    padding: 2px 6px;
    border-radius: 10px;
    margin-bottom: 3px;
    text-transform: uppercase;
  }}

  .callout-badge.purple {{ background: #7C5AD9; }}
  .callout-badge.amber {{ background: #D97706; }}
  .callout-badge.blue {{ background: #2563EB; }}

  .callout-title {{
    font-size: 12px;
    font-weight: 700;
    color: #0F172A;
    margin-bottom: 2px;
  }}

  .callout-text {{
    font-size: 11px;
    color: #475569;
    line-height: 1.38;
  }}

  .highlight-name {{
    background: #FEF3C7;
    color: #92400E;
    font-weight: 700;
    padding: 1px 4px;
    border-radius: 4px;
  }}

  /* Formula Visual */
  .formula-box {{
    background: #F8FAFC;
    border: 2px dashed #CBD5E1;
    border-radius: 12px;
    padding: 13px;
    margin-bottom: 12px;
  }}

  .formula-bar {{
    display: flex;
    height: 34px;
    border-radius: 8px;
    overflow: hidden;
    margin: 10px 0 8px 0;
    box-shadow: 0 2px 6px rgba(0,0,0,0.06);
  }}

  .bar-60 {{
    width: 60%;
    background: linear-gradient(135deg, #0D9488, #14B8A6);
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 11px;
  }}

  .bar-30 {{
    width: 30%;
    background: linear-gradient(135deg, #7C5AD9, #6366F1);
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 11px;
  }}

  .bar-10 {{
    width: 10%;
    background: linear-gradient(135deg, #EC4899, #DB2777);
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 11px;
  }}

  /* Table styling */
  table.roadmap-table {{
    width: 100%;
    border-collapse: collapse;
    margin-top: 5px;
    font-size: 11px;
  }}

  table.roadmap-table th {{
    background: #F1F5F9;
    color: #334155;
    font-weight: 700;
    text-align: left;
    padding: 7px 9px;
    border-bottom: 2px solid #E2E8F0;
  }}

  table.roadmap-table td {{
    padding: 7px 9px;
    border-bottom: 1px solid #E2E8F0;
    color: #475569;
  }}

  table.roadmap-table tr:nth-child(even) {{
    background: #F8FAFC;
  }}

  .status-badge {{
    display: inline-block;
    padding: 2px 7px;
    border-radius: 9px;
    font-size: 9.5px;
    font-weight: 700;
  }}

  .status-ready {{ background: #DCFCE7; color: #15803D; }}
  .status-building {{ background: #EFF6FF; color: #1D4ED8; }}
  .status-next {{ background: #FEF3C7; color: #B45309; }}

</style>
</head>
<body>

<!-- ========================================== PAGE 1: EXECUTIVE & DESIGN SYSTEM ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SAFAR</span>
        <span class="logo-title">Shabd (शब्द) • Ambient Vocabulary System</span>
      </div>
      <span class="doc-tag">Safar Design System Alignment</span>
    </div>

    <div class="hero-banner">
      <h1>Safar's Ambient Vocabulary System</h1>
      <p>A native, distraction-free vocabulary experience seamlessly integrated into Safar's visual identity, dark liquid glass aesthetic, and classical growth modules.</p>
      <div class="pill-row">
        <span class="hero-pill teal">✨ Safar Liquid Glass Aesthetic</span>
        <span class="hero-pill">📖 EB Garamond + Hanken Grotesk</span>
        <span class="hero-pill">🔥 Integrated Streak System</span>
        <span class="hero-pill">🧠 60/40 Spaced Repetition</span>
      </div>
    </div>

    <h2>Exact Match With Safar's Design System</h2>
    <p class="subheading">Inspected and built directly from Safar's design tokens and existing module structure.</p>

    <div class="grid-2">
      <div class="card">
        <div class="card-header">
          <div class="card-icon icon-teal">🎨</div>
          <div class="card-title">Safar Color & Glass Tokens</div>
        </div>
        <div class="card-body">
          <table class="token-table">
            <tr><td><span class="color-swatch" style="background: #131316;"></span><strong>Obsidian Canvas</strong></td><td><code>#131316</code> (Safar BgDark)</td></tr>
            <tr><td><span class="color-swatch" style="background: #1FE0BA;"></span><strong>Signature Teal</strong></td><td><code>#1FE0BA</code> (BrandTeal Accent)</td></tr>
            <tr><td><span class="color-swatch" style="background: #7C5AD9;"></span><strong>Safar Purple</strong></td><td><code>#7C5AD9</code> (SafarGlass Violet)</td></tr>
            <tr><td><span class="color-swatch" style="background: rgba(255,255,255,0.08);"></span><strong>Liquid Glass</strong></td><td>Frosted panels + white rim highlight</td></tr>
          </table>
        </div>
      </div>

      <div class="card">
        <div class="card-header">
          <div class="card-icon icon-purple">🏛️</div>
          <div class="card-title">Classical Module Naming & Fonts</div>
        </div>
        <div class="card-body">
          Safar unifies personal growth through Sanskrit/Hindi domain modules:
          <ul style="margin: 4px 0 6px 14px; line-height: 1.4;">
            <li><strong>Ekagra (एकाग्र)</strong> — Study Focus Timer</li>
            <li><strong>Nishtha (निष्ठा)</strong> — Habits &amp; Discipline</li>
            <li><strong>Mehfil (महफ़िल)</strong> — Peer Study Circle</li>
            <li><strong>Dhyan (ध्यान)</strong> — Calm &amp; Mindfulness</li>
            <li><strong>NEW: Shabd (शब्द)</strong> — Ambient Daily Words</li>
          </ul>
          Typography strictly pairs <strong>EB Garamond</strong> (literary serif for words) with <strong>Hanken Grotesk</strong> (clean UI navigation).
        </div>
      </div>
    </div>

    <div class="card" style="background: #F8FAFC; border-left: 4px solid #14B8A6; margin-top: 4px;">
      <div class="card-title" style="margin-bottom: 3px;">✨ How Users Discover Shabd in Safar</div>
      <div class="card-body">
        Users see an ambient <strong>"Word of the Day • Shabd"</strong> frosted liquid glass card directly on their Safar Home Dashboard. Tapping it opens the full-screen swipe feed. Plus, words are delivered gently via lock screen notifications and the home screen widget.
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v2.0</span>
    <span>Page 1 of 6</span>
  </div>
</div>

<!-- ========================================== PAGE 2: HOME DASHBOARD INTEGRATION ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 1</span>
        <span class="logo-title">Safar Home Dashboard Integration</span>
      </div>
      <span class="doc-tag">Home Hub Showcase</span>
    </div>

    <h2>The "Word of the Day • Shabd" Dashboard Card</h2>
    <p class="subheading">Nestled cleanly into Safar's existing home screen without cluttering the student's study tools.</p>

    <div class="showcase-layout">
      <!-- Phone Mockup Frame -->
      <div class="mockup-frame">
        <img class="mockup-img" src="{img_home}" alt="Safar Home Screen Mockup" />
      </div>

      <!-- Callout Annotations -->
      <div class="callouts-list">
        <div class="callout-item">
          <span class="callout-badge">Element 1</span>
          <div class="callout-title">Safar Brand Header & Streak</div>
          <div class="callout-text">
            Maintains Safar's signature top bar: drawer menu, Safar logo, active streak counter (<strong>🔥 12 Days</strong>), and notification bell. Reading daily words contributes to the student's global Safar streak.
          </div>
        </div>

        <div class="callout-item purple">
          <span class="callout-badge purple">Element 2</span>
          <div class="callout-title">Safar Core Modules (Ekagra, Nishtha, Dhyan)</div>
          <div class="callout-text">
            The core study tools stay front and center. Vocabulary is ambient—it enhances the dashboard rather than replacing essential study workflows.
          </div>
        </div>

        <div class="callout-item">
          <span class="callout-badge">Element 3</span>
          <div class="callout-title">The "Shabd • Daily Word" Frosted Card</div>
          <div class="callout-text">
            Styled with <code>safarFrostedPanel</code>:
            <ul style="margin: 4px 0 0 14px; line-height: 1.35;">
              <li><strong>Hero Word</strong> in classical EB Garamond serif: <em>"EPHEMERAL"</em></li>
              <li><strong>Phonetic Badge</strong> in BrandTeal: <code>/ɪˈfem.ər.əl/</code></li>
              <li><strong>Everyday Meaning</strong>: <em>"Lasting for a very short time; fleeting."</em></li>
              <li><strong>Speaker Icon</strong>: Tap to listen right from the home screen.</li>
            </ul>
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Element 4</span>
          <div class="callout-title">"Swipe to Learn" CTA</div>
          <div class="callout-text">
            Tapping the card launches the full-screen vertical swipe experience with smooth shared element transition.
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v2.0</span>
    <span>Page 2 of 6</span>
  </div>
</div>

<!-- ========================================== PAGE 3: FULL SCREEN SWIPE FEED ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 2</span>
        <span class="logo-title">Full-Screen "Shabd" Swipe Feed</span>
      </div>
      <span class="doc-tag">Core Learning Experience</span>
    </div>

    <h2>The Ambient Swipe Feed (Liquid Glass Design)</h2>
    <p class="subheading">Full-screen vertical card swipe designed for quick, immersive 10-second vocabulary moments.</p>

    <div class="showcase-layout">
      <!-- Phone Mockup Frame -->
      <div class="mockup-frame">
        <img class="mockup-img" src="{img_swipe}" alt="Safar Swipe Feed Mockup" />
      </div>

      <!-- Callout Annotations -->
      <div class="callouts-list">
        <div class="callout-item">
          <span class="callout-badge">Detail 1</span>
          <div class="callout-title">Hero Word in EB Garamond Typography</div>
          <div class="callout-text">
            Displays the word <strong>RESILIENCE</strong> in Safar's display serif font. Paired with a neon teal phonetic tag (<code>/rɪˈzɪl.jəns/</code>) and <code>[NOUN]</code> badge so pronunciation is instant.
          </div>
        </div>

        <div class="callout-item purple">
          <span class="callout-badge purple">Detail 2</span>
          <div class="callout-title">Translucent Frosted Card & Violet Rim</div>
          <div class="callout-text">
            Built using Safar's <code>SafarGlassPalette.Violet</code> rim highlight and subtle dark obsidian glass background. Soft, modern, and easy on the eyes during late-night study sessions.
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Detail 3</span>
          <div class="callout-title">Personalized Memory Example</div>
          <div class="callout-text">
            The sentence automatically embeds the student's real name: <em>"Even during tough mocks, <span class="highlight-name">Shashank</span> showed remarkable resilience."</em>
          </div>
        </div>

        <div class="callout-item">
          <span class="callout-badge">Detail 4</span>
          <div class="callout-title">Synonym Chips & Floating Glass Dock</div>
          <div class="callout-text">
            Quick-glance pills for <em>Grit</em>, <em>Perseverance</em>, and <em>Fortitude</em>. Bottom dock includes ❤️ Heart (Favorite), 🔊 Speaker (Voice Audio), and ↗️ Share Card (WhatsApp/Insta story).
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v2.0</span>
    <span>Page 3 of 6</span>
  </div>
</div>

<!-- ========================================== PAGE 4: TOPIC SELECTION ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 3</span>
        <span class="logo-title">Topic Customization Bottom Sheet</span>
      </div>
      <span class="doc-tag">Personalized Learning Goals</span>
    </div>

    <h2>Tailored to Every Student's Learning Goal</h2>
    <p class="subheading">Students choose exactly what kind of vocabulary they need—from competitive exams to daily professional conversations.</p>

    <div class="showcase-layout">
      <!-- Phone Mockup Frame -->
      <div class="mockup-frame">
        <img class="mockup-img" src="{img_topic}" alt="Topic Selector Mockup" />
      </div>

      <!-- Callout Annotations -->
      <div class="callouts-list">
        <div class="callout-item">
          <span class="callout-badge">Feature 1</span>
          <div class="callout-title">Goal-Oriented Topic Packs</div>
          <div class="callout-text">
            One-tap topic chips matching Safar's student demographics:
            <ul style="margin: 4px 0 0 14px; line-height: 1.35;">
              <li><strong>Competitive Exams</strong>: High-frequency GRE, CAT, SAT, and UPSC vocabulary.</li>
              <li><strong>Leadership &amp; Career</strong>: Executive vocabulary and persuasive workplace speech.</li>
              <li><strong>Psychology &amp; Mindset</strong>: Emotional intelligence and behavioral words.</li>
              <li><strong>Everyday Elegance</strong>: Sophisticated replacements for common conversational words.</li>
            </ul>
          </div>
        </div>

        <div class="callout-item purple">
          <span class="callout-badge purple">Feature 2</span>
          <div class="callout-title">3-Tier Difficulty Level Slider</div>
          <div class="callout-text">
            Beginner (Foundational) • Intermediate (Fluent &amp; Polished) • Mastery (Advanced / Nuanced). Beginners are never overwhelmed; GRE aspirants are never under-challenged.
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Feature 3</span>
          <div class="callout-title">Instant Feed Re-tuning</div>
          <div class="callout-text">
            Updating topic chips instantly tunes the 60% new words in the recommendation engine—no app restart required.
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v2.0</span>
    <span>Page 4 of 6</span>
  </div>
</div>

<!-- ========================================== PAGE 5: NOTIFICATIONS & WIDGET ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 4</span>
        <span class="logo-title">Lock Screen Drops & Safar Bento Widget</span>
      </div>
      <span class="doc-tag">Passive Ambient Learning</span>
    </div>

    <h2>Zero-Effort Learning Throughout the Day</h2>
    <p class="subheading">Students absorb vocabulary passively every time they check their lock screen or glance at their home screen.</p>

    <div class="showcase-layout">
      <!-- Phone Mockup Frame -->
      <div class="mockup-frame">
        <img class="mockup-img" src="{img_notif_widget}" alt="Notification & Widget Mockup" />
      </div>

      <!-- Callout Annotations -->
      <div class="callouts-list">
        <div class="callout-item">
          <span class="callout-badge">Part A</span>
          <div class="callout-title">Lock Screen Drops (4x Daily)</div>
          <div class="callout-text">
            Timed to natural study routines:
            <ul style="margin: 4px 0 0 14px; line-height: 1.35;">
              <li>🌅 <strong>09:00 AM</strong> — Morning focus word</li>
              <li>🥪 <strong>01:00 PM</strong> — Lunchtime micro-learning</li>
              <li>☕ <strong>05:00 PM</strong> — Evening tea-break word</li>
              <li>🌙 <strong>09:00 PM</strong> — Bedtime reflection</li>
            </ul>
            Notification includes interactive actions: <strong>[Listen]</strong> to hear audio directly, or <strong>[Save]</strong> to bookmark without unlocking the phone.
          </div>
        </div>

        <div class="callout-item purple">
          <span class="callout-badge purple">Part B</span>
          <div class="callout-title">Safar Bento Hub Home Screen Widget</div>
          <div class="callout-text">
            Matches Safar's existing <code>widget_safar_bento.xml</code>. Displays today's word, meaning, and streak counter on a 4x2 dark frosted card. Every phone unlock becomes a subconscious vocabulary touchpoint.
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Part C</span>
          <div class="callout-title">Zero Battery Optimization Drain</div>
          <div class="callout-text">
            Complies 100% with Google's battery sleep rules (<code>setAndAllowWhileIdle</code>). Never wakes processors unnecessarily and prevents aggressive OEM battery killers.
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v2.0</span>
    <span>Page 5 of 6</span>
  </div>
</div>

<!-- ========================================== PAGE 6: ENGINE & ROADMAP ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">ENGINE & ROADMAP</span>
        <span class="logo-title">The 60/40 Memory Engine & Implementation</span>
      </div>
      <span class="doc-tag">Technical Execution</span>
    </div>

    <h2>The "Smart Memory Formula" (In Plain English)</h2>
    <p class="subheading">How Safar locks words into long-term memory: The 60/40 Interleaved Spaced Repetition engine.</p>

    <div class="formula-box">
      <div style="font-weight: 700; color: #0F172A; font-size: 12.5px;">For Every 10 Words the Student Swipes Through:</div>
      <div class="formula-bar">
        <div class="bar-60">60% Brand New Words (6 Words)</div>
        <div class="bar-30">30% Memory Reviews (3 Words)</div>
        <div class="bar-10">10% Fav (1)</div>
      </div>
      <div class="grid-3" style="margin-top: 8px; margin-bottom: 0;">
        <div style="font-size: 11px; color: #475569;">
          <strong style="color: #0D9488;">60% New Words:</strong> Keeps the feed exciting and expands knowledge in chosen topics.
        </div>
        <div style="font-size: 11px; color: #7C5AD9;">
          <strong style="color: #7C5AD9;">30% Resurfaced Words:</strong> Re-shows words seen days ago right before they are forgotten.
        </div>
        <div style="font-size: 11px; color: #DB2777;">
          <strong style="color: #DB2777;">10% User Favorites:</strong> Injects 1 bookmarked word into the 10th slot to celebrate words they love.
        </div>
      </div>
    </div>

    <h2>Phased Implementation Roadmap</h2>
    <table class="roadmap-table">
      <thead>
        <tr>
          <th>Phase</th>
          <th>What Will Be Built</th>
          <th>Non-Tech Deliverable</th>
          <th>Est. Time</th>
          <th>Status</th>
        </tr>
      </thead>
      <tbody>
        <tr>
          <td><strong>Phase 1</strong></td>
          <td>Word Vault &amp; Storage</td>
          <td>Offline dictionary pre-bundled into app; favorites and streaks secured.</td>
          <td>2–3 Days</td>
          <td><span class="status-badge status-ready">Architected</span></td>
        </tr>
        <tr>
          <td><strong>Phase 2</strong></td>
          <td>Memory Engine</td>
          <td>60/40 Spaced Repetition algorithm + dynamic user name insertion.</td>
          <td>2 Days</td>
          <td><span class="status-badge status-ready">Architected</span></td>
        </tr>
        <tr>
          <td><strong>Phase 3</strong></td>
          <td>Swipe Feed Screen</td>
          <td>Vertical card feed in Jetpack Compose + offline voice pronunciation.</td>
          <td>3–4 Days</td>
          <td><span class="status-badge status-building">Ready to Build</span></td>
        </tr>
        <tr>
          <td><strong>Phase 4</strong></td>
          <td>Daily Word Drops</td>
          <td>Scheduled lock screen notifications at 9 AM, 1 PM, 5 PM, 9 PM.</td>
          <td>2 Days</td>
          <td><span class="status-badge status-next">Queued</span></td>
        </tr>
        <tr>
          <td><strong>Phase 5</strong></td>
          <td>Home Screen Widget</td>
          <td>Minimalist 4x2 Android widget for effortless passive learning.</td>
          <td>2 Days</td>
          <td><span class="status-badge status-next">Queued</span></td>
        </tr>
      </tbody>
    </table>

    <div class="card" style="margin-top: 10px; background: #FFFBEB; border: 1px solid #FDE68A;">
      <div class="card-title" style="color: #92400E; margin-bottom: 2px;">📋 What We Need from the Content Team to Begin:</div>
      <div class="card-body" style="color: #78350F; font-size: 11px;">
        1. <strong>Word Spreadsheet</strong>: Initial list of 500–2,000 words with columns: <code>Word</code>, <code>Part of Speech</code>, <code>Phonetic Spelling</code>, <code>Definition</code>, <code>Example with *name*</code>, <code>Category</code>.<br>
        2. <strong>Notification Schedule Sign-off</strong>: Confirmation of default delivery times (9:00 AM, 1:00 PM, 5:00 PM, 9:00 PM).
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v2.0</span>
    <span>Page 6 of 6</span>
  </div>
</div>

</body>
</html>
"""

print(f"Writing updated HTML to {html_path}...")
with open(html_path, "w", encoding="utf-8") as f:
    f.write(html_content)

print(f"Re-compiling PDF with headless Chrome at {output_pdf}...")
chrome_cmd = [
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "--headless",
    "--disable-gpu",
    "--no-pdf-header-footer",
    f"--print-to-pdf={output_pdf}",
    html_path
]

res = subprocess.run(chrome_cmd, capture_output=True, text=True)
if os.path.exists(output_pdf):
    size_kb = os.path.getsize(output_pdf) / 1024
    print(f"SUCCESS: Generated {output_pdf} ({size_kb:.1f} KB)")
else:
    print("FAILED to generate PDF")
