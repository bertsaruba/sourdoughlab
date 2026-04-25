# SourdoughLab — App Specification

**Voor:** Bert Schreuders
**Datum:** 25 april 2026
**Doel:** Climate-aware sourdough baking app voor tropisch klimaat (Aruba, 28°C jaarrond), gebaseerd op Hendrik Kleinwächter / the-bread-code methodologie. Data-driven experimenteren met variabelen om optimale bakes te ontwikkelen voor specifieke keuken/starter/meelmix combinaties.

---

## Probleemstelling

Bestaande sourdough apps en recepten zijn ontworpen voor temperate klimaten (18-22°C). Ze geven vaste tijdschema's die in een 28°C keuken leiden tot:
- Overproofed brood (fermentatie 2-3x sneller dan recept aangeeft)
- Geen aliquot-jar tracking
- Geen variabele isolatie voor experimenteren
- Geen integratie met starter type (liquid vs stiff)
- Geen koppeling tussen Hendrik's principes en praktische dagelijkse bakes

SourdoughLab lost dit op door **data-driven experimenten** mogelijk te maken: bakker logt elke bake met één variabele die wijzigt, app detecteert patronen, geeft persoonlijke aanbevelingen op basis van eigen historische data.

---

## Core methodologie: the-bread-code principes

De app implementeert Hendrik Kleinwächter's filosofie:

1. **Stiff starter (50-60% hydratatie)** als default voor warme klimaten — meer yeast activity, minder LAB activity, minder gluten degradation
2. **Lage inoculatie (1-5%)** in tropen om bulk fermentation window te verlengen tot 8-10 uur
3. **Aliquot jar tracking** als primaire indicator voor bulk-eind, niet kloktijd
4. **Variable isolation** — één variabele per bake aanpassen, alle anderen constant
5. **Slow fermentation** als kwaliteitsdriver — enzymatische ontwikkeling kost uren
6. **Geen koude retard** in tropen (deeg overproofed in fridge bij entry temp 28°C)

---

## Features

### 1. Bake Logger (core feature)

Per bake registreren:

**Constants (preset templates):**
- Meelmix (g per type)
- Hydratatie %
- Zout %
- Mix proces (mixer + tijd + snelheid)
- Bak protocol (oven temp + tijd + dutch oven ja/nee)

**Variabelen voor experiment:**
- Starter type (liquid/stiff)
- Inoculatie %
- Aliquot target % stijging
- Final proof tijd
- Autolyse/fermentolyse tijd
- Kamertemperatuur tijdens bulk

**Observaties:**
- Actuele tijden (mix start, bulk eind, vorm, bak start, uit oven, aansnijden)
- Aliquot stijging % met timestamps
- Crumb foto na aansnijden
- Smaak score (1-10) + tekst notities
- Subjectieve textuur (1-10): korst, kruim, oven spring

### 2. Aliquot Jar Tracker

- Foto-based tracking: foto van aliquot jar elke 30-60 min
- AI image analyse (Claude Vision API): bereken automatisch % stijging vanaf basis-foto
- Notificaties: "Aliquot is 25% gestegen, target nadert"
- Grafiek van stijging over tijd + temperatuur correlatie

### 3. Vagus Profile (Starter Health Tracker)

- Feeding log: tijd, ratio, meel type, water temp
- Activity rating per voeding (visueel: koepel, bubbels, geur)
- Tijd tot piek tracking
- Fridge/counter time history
- Health score over tijd
- Conversion tracking (liquid ↔ stiff)

### 4. Climate Compensation Calculator

Input: huidige kamertemperatuur, gewenste bake-eind tijd
Output: 
- Aanbevolen inoculatie % (op basis van historische data)
- Geschatte bulk fermentatie tijd
- Wanneer mixen
- Wanneer vormen
- Wanneer bakken

Gebaseerd op Hendrik's tabel + persoonlijke data van eerdere bakes.

### 5. Recipe Scaling

Input meelmix totaal (bijv. 500g) en hydratatie %, app berekent:
- Water (28°C aanbevolen voor tropen)
- Zout (2%)
- Stiff starter (3-5% adviseren bij 28°C)
- Discard hoeveelheid

### 6. AI Coach (Claude API integration)

Real-time tijdens bake:
- "Mijn deeg ziet er zo uit, wat nu?" → foto + tekst → Claude advies
- "Mijn aliquot is 30% gestegen na 5 uur, doorrgaan?" → context-aware advies
- "Vagus feeding ratio voor zondag bake?" → planning hulp
- Troubleshooting: overproofed, te slap, scheurt bij vormen

API: Anthropic Claude Sonnet 4 (of Opus voor complex troubleshooting)

### 7. Pattern Detection (na 5+ bakes)

Algorithmes detecteren in jouw data:
- "Bij 28°C met 5% stiff inoculatie is je optimale bulk gemiddeld 7u20"
- "Bakes met 2u final proof scoorden 8.2/10, met 1u proof 7.1/10"
- "70% hydratatie geeft consistent betere crumb dan 75% bij jouw meelmix"
- "Vagus presteert beter na 12u counter-rest dan direct uit fridge"

Visualisatie: scatter plots, correlation matrices, recommendation engine.

### 8. Variable Isolation Tracker

Bij nieuwe bake: app toont welke variabelen je tot nu toe hebt getest, suggereert volgende experiment:

```
Constants tested:
✓ 200/200/100 meelmix (5 bakes)
✓ 70% hydratatie (4 bakes)
✓ Stiff starter (3 bakes)

Variables tested:
✓ Inoculatie 3%, 5%, 7%
✓ Aliquot target 25%, 50%

Suggested next experiment:
→ Aliquot target 60% (extending range)
→ OR test 65% hydratatie (lower hydration)
```

### 9. Community Mode (later phase)

- Vergelijk je bakes anoniem met andere bakers
- Filter op klimaat (tropisch, mediterraan, temperate)
- Filter op meelmix
- Shared experiments: "5 bakers in Caribbean testing 5% stiff inoculation, results comparison"

### 10. Recipe Export & Import

- Export bake als markdown of PDF voor delen
- Import recepten van the-bread-code, bake log eromheen bouwen
- Print-friendly bake card voor in de keuken

### 11. Instagram Post Generator (because pics or it didn't happen 📸)

Direct vanuit een geslaagde bake een IG-post genereren via Bert's bestaande `instagram-upload-manager` skill workflow. Integratie met de drie bestaande accounts:

**Account routing (automatic):**
- **@bertaruba** — default voor bake-foto's, lifestyle/food context
- **(Future) @vagusbakes of @bertbakes** — als Bert een dedicated sourdough account opent (aanbeveling: doe dit, sourdough-IG is een actieve niche)

**Wat de feature genereert per bake:**

```
Input van bake log:
- Crumb foto (verplicht)
- Eventueel banneton/oven shot
- Bake details (meelmix, hydratatie, starter type, scores)
- Lessons learned

Output (via Claude API call met instagram-upload-manager methodologie):
- Caption met hook (mix van Nederlands/Engels, Bert's voice)
- Hashtag block voor first comment (#sourdough #realbread #wildyeast #aruba 
  #breadbakingcaribbean + niche tags zoals #thebreadcode #stiffstarter)
- Beste posttijd (zondag avond / dinsdag werkt voor sourdough community)
- Alt text voor accessibility
- Posting checklist
```

**Caption templates voor sourdough content:**

*Success post:*
> "Bake #[N] — stiff Vagus, 5% inoculatie, 7u bulk bij 28°C. 
> The-bread-code methode werkt in de tropen. Crumb is open, korst knapt, 
> Hendrik would approve 🥖"

*Experiment post:*
> "Variabele van de week: [X]. Constants: [Y]. Resultaat: [Z]. 
> Sourdough is wetenschap met meel."

*Fail post (eerlijkheid wint engagement):*
> "Pan loaf rescue na overproofed boule. 9u overnight bulk in 28°C 
> = recipe for disaster. Lessons learned, volgende keer beter. 
> Vagus is wel oké, hij vergeeft mij."

**Caption rules (Bert's voice, observable patterns):**
- Mix Nederlands + Engels
- Droog, eerlijk, soms zelfspot
- Concrete details (cijfers, technieken) — niet zweverig
- Geen overdreven emoji's
- Hashtags in first comment, niet in caption

**Workflow in de app:**
1. Na bake-completion: "Crumb foto uploaden voor IG?"
2. App pakt bake-data automatisch
3. Genereert post pack via Claude API met instagram-upload-manager logica
4. Preview: caption + hashtags + posting time
5. Bert keurt goed of bewerkt
6. "Open in Instagram" knop → switcht naar IG app, klembord heeft caption klaar

**Special features:**
- **Throwback bakes:** "1 jaar geleden vandaag" notificatie, automatisch #tbt prefix
- **Bake series:** "Variabele isolation week 3 — vandaag inoculatie test" als ongoing storyline
- **Crumb porn detection:** AI Vision analyseert of crumb foto "shot worth posting" is
- **Multi-account routing:** als Bert een dedicated bake-account opent, app routeert sourdough automatisch daar naartoe ipv @bertaruba

**Tech integration:**
- Reuse instagram-upload-manager skill structure
- Account profile bestanden bijhouden (referenties zoals MTBaruba.md)
- Markdown export per IG post, gesyncd met bake log

**Sociale leverage:**
- Sourdough community op Instagram is enorm en actief
- #thebreadcode hashtag verbindt direct met Hendrik's volgers
- Tropisch klimaat sourdough is underrepresented niche → unique angle
- Bert's data-driven approach (variabele isolation, aliquot tracking) = zeldzaam en waardevol content

---

## Tech Stack (voorstel)

**Frontend:** React Native (Android first, iOS later — zoals NVC Coach)
**Backend:** ASP.NET Core 8.0 + MySQL (consistent met C3 fleet app, RaceTimer ervaring)
**AI:** Anthropic Claude API (Sonnet 4 default, Opus voor troubleshooting)
**Vision:** Claude Vision API voor aliquot tracking + crumb analyse
**Storage:** Lokaal SQLite voor offline functionaliteit, sync naar backend
**Notifications:** Native Android notifications (alarmen voor voeding, mix, vorm, bak)

---

## MVP Scope (Phase 1)

Voor eerste werkende versie:

1. Bake Logger met constants + variabelen + observaties
2. Vagus Profile met feeding log
3. Recipe Scaling calculator
4. Climate Compensation (basis Hendrik tabel)
5. Foto opslag per bake (gallery)
6. Markdown export per bake
7. **Instagram Post Generator (basic)** — gebruikt instagram-upload-manager skill via Claude API, genereert post pack na elke bake. Routing naar @bertaruba default, future-proof voor dedicated bake account.

**Niet in MVP:**
- AI Coach real-time (Phase 2)
- Aliquot AI Vision (Phase 2)
- Pattern Detection (Phase 3, na voldoende data)
- Community Mode (Phase 3)
- Crumb porn AI detection (Phase 3)
- Throwback bakes notificaties (Phase 2)

---

## Data Model (voorlopig)

```sql
-- Bakes
CREATE TABLE bakes (
  id INT PRIMARY KEY,
  bake_number INT,
  date DATE,
  ambient_temp_c DECIMAL,
  notes TEXT
);

-- Bake Recipe (constants)
CREATE TABLE bake_recipes (
  bake_id INT,
  flour_type VARCHAR,
  flour_amount_g INT,
  water_g INT,
  salt_g INT,
  hydration_pct DECIMAL
);

-- Bake Process (variables)
CREATE TABLE bake_process (
  bake_id INT,
  starter_type ENUM('liquid','stiff'),
  starter_hydration_pct INT,
  inoculation_pct DECIMAL,
  starter_amount_g INT,
  autolyse_minutes INT,
  bulk_start TIMESTAMP,
  bulk_end TIMESTAMP,
  shape_time TIMESTAMP,
  proof_minutes INT,
  bake_start TIMESTAMP,
  bake_end TIMESTAMP
);

-- Aliquot Tracking
CREATE TABLE aliquot_readings (
  bake_id INT,
  timestamp TIMESTAMP,
  rise_pct DECIMAL,
  photo_url VARCHAR
);

-- Bake Results
CREATE TABLE bake_results (
  bake_id INT,
  taste_score INT,
  crust_score INT,
  crumb_score INT,
  oven_spring_score INT,
  overall_score INT,
  notes TEXT,
  crumb_photo_url VARCHAR
);

-- Vagus Profile
CREATE TABLE starter_feedings (
  id INT PRIMARY KEY,
  starter_name VARCHAR DEFAULT 'Vagus',
  timestamp TIMESTAMP,
  ratio VARCHAR,
  flour_type VARCHAR,
  water_temp_c DECIMAL,
  ambient_temp_c DECIMAL,
  hours_to_peak DECIMAL,
  activity_score INT
);
```

---

## Eerste use case: Bert's stiff starter experimenten

App startup data — Bake #1 is al uitgevoerd:

**Bake #1 (Za 25 apr 2026):**
- Liquid Vagus, 20% inoculatie
- 4u fermentolyse + 9u overnight bulk
- Resultaat: overproofed, gerescued als pan loaf
- Lesson: te veel totale fermentatie voor 28°C

**Bake #2 (Zo 26 apr 2026, gepland):**
- Stiff Vagus, 5% inoculatie (25g)
- Geen autolyse, 7-8u bulk overdag
- Aliquot target 25-50%
- Final proof 1-2u
- Te testen: stiff starter methode werkt in Aruba

**Bake #3 e.v. — variabel isolation experiments per Hendrik methodologie**

---

## Open vragen

1. Android only (zoals NVC Coach) of cross-platform via React Native?
2. Aliquot AI vision via Claude API of OpenCV lokaal?
3. Multi-starter support (Vagus + future starters) of single starter focus?
4. Sync naar cloud verplicht of optioneel?
5. Backup strategie voor bake history?

---

## Volgende stappen

1. MVP feature lijst valideren
2. Wireframes maken voor 5 core schermen (Logger, Vagus, Calculator, Climate, History)
3. Data model finaliseren
4. Claude Code prompt schrijven voor MVP development
5. Pilot met Bert's bakes om data model te valideren
