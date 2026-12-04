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

print("Encoding images...")
img_swipe = img_to_b64("mockup_swipe_feed.jpg")
img_topic = img_to_b64("mockup_topic_selector.jpg")
img_notif_widget = img_to_b64("mockup_notification_widget.jpg")

print("Generating HTML content...")
html_content = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<title>Safar Vocabulary & Word of the Day - Visual Blueprint</title>
<style>
  @import url('https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&family=Playfair+Display:ital,wght@0,600;0,700;1,600&display=swap');

  @page {{
    size: A4 portrait;
    margin: 10mm 12mm 12mm 12mm;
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
    font-size: 13px;
    -webkit-print-color-adjust: exact !important;
    print-color-adjust: exact !important;
  }}

  .page {{
    page-break-after: always;
    height: 100%;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding-bottom: 5px;
    position: relative;
  }}

  .page:last-child {{
    page-break-after: avoid;
  }}

  /* Header & Branding */
  .brand-bar {{
    display: flex;
    justify-content: space-between;
    align-items: center;
    border-bottom: 2px solid #F1F5F9;
    padding-bottom: 8px;
    margin-bottom: 12px;
  }}

  .logo-group {{
    display: flex;
    align-items: center;
    gap: 8px;
  }}

  .logo-badge {{
    background: linear-gradient(135deg, #6366F1, #4F46E5);
    color: #FFFFFF;
    font-weight: 800;
    font-size: 14px;
    padding: 4px 10px;
    border-radius: 8px;
    letter-spacing: 0.5px;
  }}

  .logo-title {{
    font-size: 14px;
    font-weight: 700;
    color: #0F172A;
  }}

  .doc-tag {{
    background-color: #EEF2FF;
    color: #4F46E5;
    font-weight: 600;
    font-size: 11px;
    padding: 4px 10px;
    border-radius: 20px;
    border: 1px solid #E0E7FF;
  }}

  /* Page Footer */
  .page-footer {{
    border-top: 1px solid #E2E8F0;
    padding-top: 6px;
    margin-top: 8px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 10px;
    color: #94A3B8;
  }}

  /* Headings */
  h1 {{
    font-size: 24px;
    font-weight: 800;
    color: #0F172A;
    letter-spacing: -0.5px;
    margin-bottom: 6px;
  }}

  h2 {{
    font-size: 18px;
    font-weight: 700;
    color: #0F172A;
    letter-spacing: -0.3px;
    margin-bottom: 4px;
  }}

  .subheading {{
    font-size: 13px;
    color: #64748B;
    margin-bottom: 14px;
  }}

  /* Cover Card */
  .hero-banner {{
    background: linear-gradient(135deg, #0F172A 0%, #1E1B4B 100%);
    color: #FFFFFF;
    border-radius: 16px;
    padding: 24px 22px;
    margin-bottom: 16px;
    box-shadow: 0 10px 25px -5px rgba(15, 23, 42, 0.2);
  }}

  .hero-banner h1 {{
    color: #FFFFFF;
    font-size: 26px;
    margin-bottom: 8px;
  }}

  .hero-banner p {{
    color: #CBD5E1;
    font-size: 14px;
    max-width: 90%;
    line-height: 1.5;
  }}

  .pill-row {{
    display: flex;
    gap: 8px;
    margin-top: 14px;
  }}

  .hero-pill {{
    background: rgba(255, 255, 255, 0.12);
    border: 1px solid rgba(255, 255, 255, 0.2);
    color: #F8FAFC;
    font-size: 11px;
    font-weight: 600;
    padding: 4px 12px;
    border-radius: 20px;
  }}

  /* Grid layouts */
  .grid-2 {{
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 12px;
    margin-bottom: 12px;
  }}

  .grid-3 {{
    display: grid;
    grid-template-columns: 1fr 1fr 1fr;
    gap: 10px;
    margin-bottom: 12px;
  }}

  .card {{
    background: #FFFFFF;
    border: 1px solid #E2E8F0;
    border-radius: 12px;
    padding: 14px;
    box-shadow: 0 2px 4px rgba(0, 0, 0, 0.02);
  }}

  .card-header {{
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 6px;
  }}

  .card-icon {{
    width: 28px;
    height: 28px;
    border-radius: 8px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 14px;
  }}

  .icon-purple {{ background: #EEF2FF; color: #4F46E5; }}
  .icon-green {{ background: #ECFDF5; color: #059669; }}
  .icon-amber {{ background: #FFFBEB; color: #D97706; }}
  .icon-blue {{ background: #EFF6FF; color: #2563EB; }}

  .card-title {{
    font-size: 13px;
    font-weight: 700;
    color: #0F172A;
  }}

  .card-body {{
    font-size: 12px;
    color: #475569;
    line-height: 1.45;
  }}

  /* Visual Showcase Container (Mockup + Labels) */
  .showcase-layout {{
    display: grid;
    grid-template-columns: 280px 1fr;
    gap: 16px;
    align-items: start;
    margin-top: 6px;
  }}

  .mockup-frame {{
    background: #0F172A;
    border-radius: 18px;
    padding: 6px;
    box-shadow: 0 12px 30px -5px rgba(15, 23, 42, 0.35);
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
    gap: 10px;
  }}

  .callout-item {{
    background: #F8FAFC;
    border: 1px solid #E2E8F0;
    border-left: 4px solid #6366F1;
    border-radius: 10px;
    padding: 10px 12px;
  }}

  .callout-item.green {{
    border-left-color: #10B981;
  }}

  .callout-item.amber {{
    border-left-color: #F59E0B;
  }}

  .callout-item.blue {{
    border-left-color: #3B82F6;
  }}

  .callout-badge {{
    display: inline-block;
    background: #6366F1;
    color: #FFFFFF;
    font-size: 10px;
    font-weight: 800;
    padding: 2px 7px;
    border-radius: 12px;
    margin-bottom: 4px;
    text-transform: uppercase;
  }}

  .callout-badge.green {{ background: #10B981; }}
  .callout-badge.amber {{ background: #F59E0B; }}
  .callout-badge.blue {{ background: #3B82F6; }}

  .callout-title {{
    font-size: 13px;
    font-weight: 700;
    color: #0F172A;
    margin-bottom: 2px;
  }}

  .callout-text {{
    font-size: 11.5px;
    color: #475569;
    line-height: 1.4;
  }}

  /* Highlighting text */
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
    border-radius: 14px;
    padding: 16px;
    margin-bottom: 14px;
  }}

  .formula-bar {{
    display: flex;
    height: 38px;
    border-radius: 10px;
    overflow: hidden;
    margin: 12px 0 10px 0;
    box-shadow: 0 2px 6px rgba(0,0,0,0.06);
  }}

  .bar-60 {{
    width: 60%;
    background: linear-gradient(135deg, #6366F1, #4F46E5);
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 12px;
  }}

  .bar-30 {{
    width: 30%;
    background: linear-gradient(135deg, #3B82F6, #2563EB);
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 12px;
  }}

  .bar-10 {{
    width: 10%;
    background: linear-gradient(135deg, #EC4899, #DB2777);
    color: #FFFFFF;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 12px;
  }}

  /* Table styling */
  table.roadmap-table {{
    width: 100%;
    border-collapse: collapse;
    margin-top: 6px;
    font-size: 11.5px;
  }}

  table.roadmap-table th {{
    background: #F1F5F9;
    color: #334155;
    font-weight: 700;
    text-align: left;
    padding: 8px 10px;
    border-bottom: 2px solid #E2E8F0;
  }}

  table.roadmap-table td {{
    padding: 8px 10px;
    border-bottom: 1px solid #E2E8F0;
    color: #475569;
  }}

  table.roadmap-table tr:nth-child(even) {{
    background: #F8FAFC;
  }}

  .status-badge {{
    display: inline-block;
    padding: 2px 8px;
    border-radius: 10px;
    font-size: 10px;
    font-weight: 700;
  }}

  .status-ready {{ background: #DCFCE7; color: #15803D; }}
  .status-building {{ background: #EFF6FF; color: #1D4ED8; }}
  .status-next {{ background: #FEF3C7; color: #B45309; }}

</style>
</head>
<body>

<!-- ========================================== PAGE 1 ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SAFAR</span>
        <span class="logo-title">Ambient Vocabulary & Daily Word System</span>
      </div>
      <span class="doc-tag">Visual Blueprint & Product Architecture</span>
    </div>

    <div class="hero-banner">
      <h1>Ambient Vocabulary Learning</h1>
      <p>A simple visual guide to what we are building, how it looks in students' hands, and how it turns effortless daily phone interactions into long-term vocabulary mastery.</p>
      <div class="pill-row">
        <span class="hero-pill">✨ Monkey Taps Inspired</span>
        <span class="hero-pill">📱 100% Jetpack Compose</span>
        <span class="hero-pill">🧠 60/40 Spaced Repetition</span>
        <span class="hero-pill">🔋 Zero-Battery Notification Drops</span>
      </div>
    </div>

    <h2>Core Architecture in 4 Simple Pillars</h2>
    <p class="subheading">Everything non-technical stakeholders need to understand how the feature works.</p>

    <div class="grid-2">
      <div class="card">
        <div class="card-header">
          <div class="card-icon icon-purple">📱</div>
          <div class="card-title">1. Vertical Swipe Feed</div>
        </div>
        <div class="card-body">
          Like TikTok or Instagram Reels, but with words. Students swipe through bite-sized, distraction-free cards with audio pronunciation and simple definitions.
        </div>
      </div>

      <div class="card">
        <div class="card-header">
          <div class="card-icon icon-green">❤️</div>
          <div class="card-title">2. Personalized Examples</div>
        </div>
        <div class="card-body">
          Example sentences automatically swap in the student's real name (e.g. <em>"Shashank demonstrated resilience"</em>), creating an emotional hook that helps words stick.
        </div>
      </div>

      <div class="card">
        <div class="card-header">
          <div class="card-icon icon-amber">🔔</div>
          <div class="card-title">3. Ambient Word Drops</div>
        </div>
        <div class="card-body">
          Gentle notifications throughout the day (9 AM, 1 PM, 5 PM, 9 PM) bring words to the lock screen. No app opening required for passive learning.
        </div>
      </div>

      <div class="card">
        <div class="card-header">
          <div class="card-icon icon-blue">🧩</div>
          <div class="card-title">4. Home Screen Widget</div>
        </div>
        <div class="card-body">
          A minimalist "Word of the Day" card on the phone's home screen. Every time students glance at their phone, they effortlessly absorb a new word.
        </div>
      </div>
    </div>

    <div class="card" style="background: #F8FAFC; border-left: 4px solid #4F46E5;">
      <div class="card-title" style="margin-bottom: 4px;">🚀 100% Offline & Private Guarantee</div>
      <div class="card-body">
        The entire dictionary and audio pronunciation engine run <strong>completely offline on the device</strong>. Students on subways, rural areas, or low mobile data can learn uninterrupted, and their reading streaks and favorites never leave their phone.
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v1.0</span>
    <span>Page 1 of 5</span>
  </div>
</div>

<!-- ========================================== PAGE 2 ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 1</span>
        <span class="logo-title">The Ambient Swipe Feed (In-App Experience)</span>
      </div>
      <span class="doc-tag">Core Learning Feed</span>
    </div>

    <h2>How the Learning Card Looks & Feels</h2>
    <p class="subheading">Clean, elegant, and distraction-free typography designed for 10-second micro-learning sessions.</p>

    <div class="showcase-layout">
      <!-- Phone Mockup Frame -->
      <div class="mockup-frame">
        <img class="mockup-img" src="{img_swipe}" alt="Swipe Feed Mockup" />
      </div>

      <!-- Callout Annotations -->
      <div class="callouts-list">
        <div class="callout-item">
          <span class="callout-badge">Label 1</span>
          <div class="callout-title">Hero Word & Phonetics</div>
          <div class="callout-text">
            Displays the word in bold, premium typography with both IPA spelling (<code>/rɪˈzɪl.jəns/</code>) and plain phonetic respelling so learners instantly know how to say it without guesswork.
          </div>
        </div>

        <div class="callout-item green">
          <span class="callout-badge green">Label 2</span>
          <div class="callout-title">One-Tap Native Audio Pronunciation</div>
          <div class="callout-text">
            Tapping the speaker icon speaks the word out loud in clear English using Android's native voice engine. Works 100% offline with zero extra download size.
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Label 3</span>
          <div class="callout-title">Personalized Memory Example</div>
          <div class="callout-text">
            The sentence automatically features the user's name: <em>"<span class="highlight-name">Shashank</span> showed remarkable resilience..."</em>. Scientific studies show self-referential encoding boosts retention by over 300%.
          </div>
        </div>

        <div class="callout-item blue">
          <span class="callout-badge blue">Label 4</span>
          <div class="callout-title">Micro-Actions Dock (Save, Topic, Share)</div>
          <div class="callout-text">
            ❤️ <strong>Heart</strong>: Saves to favorites (guarantees resurfacing in future feeds).<br>
            🏷️ <strong>Topics</strong>: Opens the category filter sheet.<br>
            ↗️ <strong>Share</strong>: Exports a beautiful Instagram / WhatsApp story card.
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v1.0</span>
    <span>Page 2 of 5</span>
  </div>
</div>

<!-- ========================================== PAGE 3 ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 2</span>
        <span class="logo-title">Topic Customization & Personal Goals</span>
      </div>
      <span class="doc-tag">Topic Bottom Sheet</span>
    </div>

    <h2>Tailored to Every Student's Learning Goal</h2>
    <p class="subheading">Students select what kind of vocabulary they want to master—from competitive exams to daily conversations.</p>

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
            Students can toggle topics with one tap:
            <ul style="margin: 4px 0 0 16px; line-height: 1.4;">
              <li><strong>Competitive Exams</strong>: High-frequency GRE, CAT, SAT, and UPSC vocabulary.</li>
              <li><strong>Career & Leadership</strong>: Persuasive, professional workplace communication.</li>
              <li><strong>Psychology & Mindset</strong>: Emotional intelligence and behavioral words.</li>
              <li><strong>Everyday Elegance</strong>: Sophisticated replacements for common words.</li>
            </ul>
          </div>
        </div>

        <div class="callout-item green">
          <span class="callout-badge green">Feature 2</span>
          <div class="callout-title">3-Tier Difficulty Slider</div>
          <div class="callout-text">
            Beginner (Foundational) • Intermediate (Fluent & Polished) • Mastery (Advanced & Nuanced). Prevents learners from feeling overwhelmed or bored.
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Feature 3</span>
          <div class="callout-title">Instant Feed Re-tuning</div>
          <div class="callout-text">
            The moment a student selects new topics, the 60% fresh words in their feed immediately adjust to match their new focus—no app restart needed.
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v1.0</span>
    <span>Page 3 of 5</span>
  </div>
</div>

<!-- ========================================== PAGE 4 ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">SCREEN 3 & 4</span>
        <span class="logo-title">Ambient Lock Screen Drops & Home Screen Widget</span>
      </div>
      <span class="doc-tag">Zero-Effort Learning</span>
    </div>

    <h2>Passive Learning in the Background</h2>
    <p class="subheading">Students learn continuously without needing to open the app, through timed lock screen drops and home screen cards.</p>

    <div class="showcase-layout">
      <!-- Phone Mockup Frame -->
      <div class="mockup-frame">
        <img class="mockup-img" src="{img_notif_widget}" alt="Notification & Widget Mockup" />
      </div>

      <!-- Callout Annotations -->
      <div class="callouts-list">
        <div class="callout-item">
          <span class="callout-badge">Part A</span>
          <div class="callout-title">Lock Screen Word Drops (4x Daily)</div>
          <div class="callout-text">
            Delivered at gentle intervals throughout the day:
            <ul style="margin: 4px 0 0 16px; line-height: 1.4;">
              <li>🌅 <strong>09:00 AM</strong> — Morning focus word</li>
              <li>🥪 <strong>01:00 PM</strong> — Lunchtime micro-learning</li>
              <li>☕ <strong>05:00 PM</strong> — Evening tea-break word</li>
              <li>🌙 <strong>09:00 PM</strong> — Nighttime reflection</li>
            </ul>
            Includes quick action buttons: <strong>[Listen]</strong> to hear audio directly, or <strong>[Save]</strong> to bookmark without unlocking.
          </div>
        </div>

        <div class="callout-item green">
          <span class="callout-badge green">Part B</span>
          <div class="callout-title">Home Screen "Word of the Day" Widget</div>
          <div class="callout-text">
            A beautiful 4x2 dark card placed directly on the user's Android home screen. Every time they unlock their phone to check messages, they passively absorb a new word, its definition, and phonetic pronunciation.
          </div>
        </div>

        <div class="callout-item amber">
          <span class="callout-badge amber">Part C</span>
          <div class="callout-title">Zero Battery Optimization Drain</div>
          <div class="callout-text">
            Follows Google's strict power-saving guidelines (<code>setAndAllowWhileIdle</code>). It never keeps phone processors awake, protecting battery life 100%.
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v1.0</span>
    <span>Page 4 of 5</span>
  </div>
</div>

<!-- ========================================== PAGE 5 ========================================== -->
<div class="page">
  <div>
    <div class="brand-bar">
      <div class="logo-group">
        <span class="logo-badge">ENGINE & ROADMAP</span>
        <span class="logo-title">The Recommendation Formula & Rollout Plan</span>
      </div>
      <span class="doc-tag">Engineering Strategy</span>
    </div>

    <h2>The "Smart Memory Formula" (In Plain English)</h2>
    <p class="subheading">Why users remember words long-term: The 60/40 Interleaved Spaced Repetition engine.</p>

    <div class="formula-box">
      <div style="font-weight: 700; color: #0F172A; font-size: 13px;">Every 10 Words the User Swipes Through:</div>
      <div class="formula-bar">
        <div class="bar-60">60% Brand New Words (6 Words)</div>
        <div class="bar-30">30% Memory Reviews (3 Words)</div>
        <div class="bar-10">10% Fav (1)</div>
      </div>
      <div class="grid-3" style="margin-top: 10px; margin-bottom: 0;">
        <div style="font-size: 11px; color: #475569;">
          <strong style="color: #4F46E5;">60% New Words:</strong> Keeps the app fun and fresh, matched to the student's chosen topic.
        </div>
        <div style="font-size: 11px; color: #475569;">
          <strong style="color: #2563EB;">30% Resurfaced Words:</strong> Re-shows words seen days ago right before they are forgotten.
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
          <td>Word Vault & Storage</td>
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

    <div class="card" style="margin-top: 14px; background: #FFFBEB; border: 1px solid #FDE68A;">
      <div class="card-title" style="color: #92400E; margin-bottom: 2px;">📋 What We Need to Begin:</div>
      <div class="card-body" style="color: #78350F; font-size: 11px;">
        1. <strong>Word Spreadsheet</strong>: Initial list of 500–2,000 words with columns: <code>Word</code>, <code>Part of Speech</code>, <code>Phonetic Spelling</code>, <code>Definition</code>, <code>Example with *name*</code>, <code>Category</code>.<br>
        2. <strong>Notification Timing Approval</strong>: Confirmation of default delivery times (e.g. 9:00 AM &amp; 8:00 PM).
      </div>
    </div>
  </div>

  <div class="page-footer">
    <span>Safar Android Architecture • Visual Blueprint v1.0</span>
    <span>Page 5 of 5</span>
  </div>
</div>

</body>
</html>
"""

print(f"Writing HTML to {html_path}...")
with open(html_path, "w", encoding="utf-8") as f:
    f.write(html_content)

print(f"Converting HTML to PDF with headless Chrome at {output_pdf}...")
chrome_cmd = [
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "--headless",
    "--disable-gpu",
    "--no-pdf-header-footer",
    f"--print-to-pdf={output_pdf}",
    html_path
]

res = subprocess.run(chrome_cmd, capture_output=True, text=True)
print("Chrome output:", res.stdout, res.stderr)

if os.path.exists(output_pdf):
    size_kb = os.path.getsize(output_pdf) / 1024
    print(f"SUCCESS: Generated {output_pdf} ({size_kb:.1f} KB)")
else:
    print("FAILED to generate PDF")
