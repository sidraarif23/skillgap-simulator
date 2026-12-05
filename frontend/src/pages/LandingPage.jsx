import { Link } from 'react-router-dom';

/**
 * Minimal, editorial landing page using an open canvas, organic SVG connectors,
 * and a curved readiness arc instead of boxed card grids.
 */
export default function LandingPage() {
  return (
    <div className="landing-canvas">
      {/* Asymmetric Split Hero — open typography + floating curved readiness visual */}
      <section className="landing-hero">
        <div className="landing-hero-copy">
          <span className="landing-eyebrow">
            <span className="landing-eyebrow-dot" />
            Evidence-Based Placement Readiness
          </span>

          <h1 className="landing-title">
            Prove your skills.
            <br />
            Spot{' '}
            <span className="landing-highlight">
              real gaps
              <svg
                className="landing-underline-svg"
                viewBox="0 0 220 18"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M4 13C58 4 152 3 216 11"
                  stroke="#1f7a63"
                  strokeWidth="4.5"
                  strokeLinecap="round"
                />
              </svg>
            </span>
            .
          </h1>

          <p className="landing-subtitle">
            Go beyond resume claims with short, practical Java, OOP, Data Structures,
            and read-only SQL tasks—built to separate what you have mastered from what
            still needs targeted practice.
          </p>

          <div className="landing-actions">
            <Link to="/login" className="btn btn-primary landing-cta-primary">
              Start Assessment <span aria-hidden="true">-&gt;</span>
            </Link>
            <Link to="/login?mode=register" className="landing-cta-link">
              Create student account
            </Link>
          </div>
        </div>

        {/* Organic Readiness Arc Visual (no rectangular boxes) */}
        <div className="landing-hero-visual" aria-hidden="true">
          <div className="landing-blob" />

          <svg className="landing-arc-svg" viewBox="0 0 380 340" fill="none">
            {/* Soft dashed orbital tracks */}
            <path
              d="M52 248C46 138 118 52 216 52C294 52 346 106 346 184"
              stroke="#165143"
              strokeOpacity="0.22"
              strokeWidth="2"
              strokeDasharray="6 7"
            />
            <path
              d="M92 284C144 314 236 314 298 266"
              stroke="#1f7a63"
              strokeOpacity="0.25"
              strokeWidth="2"
              strokeDasharray="5 6"
            />

            {/* Central Readiness Gauge Ring */}
            <circle cx="192" cy="176" r="76" fill="#ffffff" fillOpacity="0.92" stroke="#d6e2de" strokeWidth="2" />
            <circle
              cx="192"
              cy="176"
              r="62"
              stroke="#e7f3ef"
              strokeWidth="11"
            />
            <path
              d="M192 114A62 62 0 1 1 139 208"
              stroke="#1f7a63"
              strokeWidth="11"
              strokeLinecap="round"
            />
            <text
              x="192"
              y="171"
              textAnchor="middle"
              fill="#0f3d32"
              fontSize="28"
              fontWeight="800"
            >
              82%
            </text>
            <text
              x="192"
              y="194"
              textAnchor="middle"
              fill="#566863"
              fontSize="11.5"
              fontWeight="600"
            >
              READINESS
            </text>
          </svg>

          {/* Floating organic outcome pills */}
          <div className="landing-orbit-pill landing-orbit-pill--demo">
            <span className="landing-pill-dot landing-pill-dot--demo" />
            <span>
              <strong>Demonstrated</strong>
              <small>&gt;= 75% proven</small>
            </span>
          </div>

          <div className="landing-orbit-pill landing-orbit-pill--gap">
            <span className="landing-pill-dot landing-pill-dot--gap" />
            <span>
              <strong>Needs Improvement</strong>
              <small>Targeted drill</small>
            </span>
          </div>

          <div className="landing-orbit-pill landing-orbit-pill--untested">
            <span className="landing-pill-dot landing-pill-dot--untested" />
            <span>
              <strong>Untested</strong>
              <small>0 tasks attempted</small>
            </span>
          </div>
        </div>
      </section>

      {/* Open Flowing 3-Step Journey connected by a curved wave */}
      <section className="landing-journey" aria-label="How SkillGap Simulator works">
        <div className="landing-journey-track" aria-hidden="true">
          <svg viewBox="0 0 900 70" fill="none" preserveAspectRatio="none">
            <path
              d="M40 38C210 6 330 66 460 34C590 4 720 62 860 30"
              stroke="#165143"
              strokeOpacity="0.24"
              strokeWidth="2.2"
              strokeDasharray="6 7"
            />
          </svg>
        </div>

        <div className="landing-steps">
          <div className="landing-step">
            <span className="landing-step-num">01</span>
            <h3>Target a Role</h3>
            <p>Inspect the skill map and pass thresholds for Java Developer Intern.</p>
          </div>

          <div className="landing-step">
            <span className="landing-step-num">02</span>
            <h3>Solve Practical Tasks</h3>
            <p>Complete concept, debugging, Java rubric, and live SQL sandbox queries.</p>
          </div>

          <div className="landing-step">
            <span className="landing-step-num">03</span>
            <h3>Practice &amp; Retake</h3>
            <p>Drill weak areas directly from your report and track score growth.</p>
          </div>
        </div>
      </section>

      {/* Minimal Pill Ribbon Footer */}
      <section className="landing-ribbon">
        <span className="landing-ribbon-label">Core Evaluated Areas</span>
        <div className="landing-ribbon-pills">
          <span className="landing-topic-pill">Java Fundamentals</span>
          <span className="landing-topic-pill">Object-Oriented Programming</span>
          <span className="landing-topic-pill">Read-Only SQL Sandbox</span>
          <span className="landing-topic-pill">Basic Data Structures</span>
        </div>
      </section>
    </div>
  );
}

