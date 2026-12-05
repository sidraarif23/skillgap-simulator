import { useEffect, useMemo, useRef } from 'react';

/**
 * 85 distinct, stylish duotone SVG doodles (no repeats) representing college,
 * study, books, coding, and placement prep.
 */
const DOODLE_ITEMS = [
  {
    id: 'grad-cap',
    size: 104,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M60 22L14 44L60 66L106 44L60 22Z" fill="#a7f3d0" stroke="#14532d" />
        <path d="M32 53V77C32 85 44.5 92 60 92C75.5 92 88 85 88 77V53" fill="#6ee7b7" stroke="#14532d" />
        <path d="M98 48V78" stroke="#d97706" strokeWidth="2.6" />
        <circle cx="98" cy="82" r="4.5" fill="#fbbf24" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'open-book',
    size: 118,
    svg: (
      <svg viewBox="0 0 140 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M70 30C55 21 30 21 16 27V88C30 82 55 82 70 91C85 82 110 82 124 88V27C110 21 85 21 70 30Z" fill="#fef3c7" stroke="#1e3a34" />
        <path d="M70 30V91" stroke="#1e3a34" />
        <path d="M94 25V50L100 45L106 50V25" fill="#fb7185" stroke="#be123c" />
        <path d="M29 43H55M29 55H55M29 67H48M85 57H111M85 69H104" stroke="#0f766e" />
      </svg>
    ),
  },
  {
    id: 'book-stack',
    size: 112,
    svg: (
      <svg viewBox="0 0 130 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="24" y="24" width="76" height="20" rx="5" fill="#bae6fd" stroke="#0369a1" />
        <path d="M36 24V44" stroke="#0369a1" />
        <rect x="18" y="48" width="84" height="22" rx="5" fill="#fde68a" stroke="#b45309" />
        <path d="M86 48V70" stroke="#b45309" />
        <rect x="28" y="74" width="78" height="22" rx="5" fill="#fecdd3" stroke="#be123c" />
        <path d="M42 74V96M54 85H92" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'pencil-ruler',
    size: 102,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="26" y="72" width="72" height="20" rx="4" transform="rotate(-45 62 82)" fill="#99f6e4" stroke="#0f766e" />
        <path d="M25 84L75 34L89 48L39 98L21 102L25 84Z" fill="#fcd34d" stroke="#92400e" />
        <path d="M68 41L82 55" stroke="#be123c" />
        <path d="M75 34L81 28C84 25 88 25 91 28L95 32C98 35 98 39 95 42L89 48" fill="#fda4af" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'lightbulb',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M55 24C39 24 28 36 28 51C28 61 34 69 40 75C43 78 44 82 44 86H66C66 82 67 78 70 75C76 69 82 61 82 51C82 36 71 24 55 24Z" fill="#fde047" stroke="#a16207" />
        <path d="M48 64C48 56 62 56 62 64" stroke="#a16207" />
        <path d="M46 93H64M49 101H61" stroke="#475569" strokeWidth="2.6" />
        <path d="M55 10V17M21 26L27 31M89 26L83 31M14 52H21M89 52H96" stroke="#f59e0b" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'notebook-coffee',
    size: 114,
    svg: (
      <svg viewBox="0 0 130 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="20" y="22" width="64" height="80" rx="7" fill="#ddd6fe" stroke="#5b21b6" />
        <path d="M33 22V102M43 42H72M43 56H72M43 70H62" stroke="#5b21b6" />
        <path d="M15 36H24M15 52H24M15 68H24M15 84H24" stroke="#7c3aed" strokeWidth="2.6" />
        <path d="M92 66H114V82C114 89 109 94 103 94C97 94 92 89 92 82V66Z" fill="#fdba74" stroke="#9a3412" />
        <path d="M114 71H119C122 71 124 73 124 76C124 79 122 81 119 81H114" stroke="#9a3412" />
        <path d="M99 58C99 54 103 52 103 48M107 58C107 54 111 52 111 48" stroke="#ea580c" />
      </svg>
    ),
  },
  {
    id: 'code-laptop',
    size: 112,
    svg: (
      <svg viewBox="0 0 130 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="24" y="22" width="82" height="54" rx="6" fill="#e0f2fe" stroke="#0369a1" />
        <path d="M14 82H116L108 92H22L14 82Z" fill="#bae6fd" stroke="#0369a1" />
        <path d="M52 42L42 49L52 56M78 42L88 49L78 56M69 38L61 60" stroke="#0f766e" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'trophy',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M34 24H76V48C76 62 66 72 55 72C44 72 34 62 34 48V24Z" fill="#fde68a" stroke="#b45309" />
        <path d="M34 32H22C20 44 26 52 34 52M76 32H88C90 44 84 52 76 52" stroke="#d97706" />
        <path d="M55 72V88M41 96H69L65 88H45L41 96Z" fill="#fcd34d" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'backpack',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M44 28C44 20 76 20 76 28" stroke="#065f46" strokeWidth="2.6" />
        <rect x="28" y="30" width="64" height="70" rx="16" fill="#6ee7b7" stroke="#065f46" />
        <rect x="38" y="60" width="44" height="28" rx="7" fill="#fef3c7" stroke="#065f46" />
        <path d="M34 48H86M54 70H66" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'headphones',
    size: 94,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.3" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 68V58C26 39 41 24 60 24C79 24 94 39 94 58V68" stroke="#4c1d95" strokeWidth="3" />
        <rect x="20" y="62" width="16" height="30" rx="7" fill="#c4b5fd" stroke="#4c1d95" />
        <rect x="84" y="62" width="16" height="30" rx="7" fill="#c4b5fd" stroke="#4c1d95" />
      </svg>
    ),
  },
  {
    id: 'paper-plane',
    size: 92,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M18 54L100 22L74 88L54 64L18 54Z" fill="#bae6fd" stroke="#0284c7" />
        <path d="M100 22L54 64V84L65 73" stroke="#0284c7" />
        <path d="M14 78C24 84 32 82 38 76" stroke="#38bdf8" strokeDasharray="4 4" />
      </svg>
    ),
  },
  {
    id: 'desk-lamp',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M38 96H82L76 86H44L38 96Z" fill="#94a3b8" stroke="#334155" />
        <path d="M58 86L42 54L66 32" stroke="#334155" strokeWidth="2.6" />
        <path d="M56 26L88 38L74 58L52 48L56 26Z" fill="#fca5a5" stroke="#991b1b" />
        <path d="M84 56L94 72M74 62L78 76" stroke="#f59e0b" strokeDasharray="3 4" />
      </svg>
    ),
  },
  {
    id: 'pomodoro-clock',
    size: 92,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="60" cy="64" r="32" fill="#fecdd3" stroke="#be123c" />
        <circle cx="60" cy="64" r="24" fill="#fff1f2" stroke="#be123c" />
        <path d="M60 48V64L71 70" stroke="#9f1239" strokeWidth="2.5" />
        <path d="M32 34L42 26M88 34L78 26M54 24H66" stroke="#be123c" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'certificate',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M45 62L38 94L55 85L72 94L65 62" fill="#fda4af" stroke="#9f1239" />
        <circle cx="55" cy="44" r="23" fill="#fde68a" stroke="#b45309" />
        <path d="M46 44L52 50L65 37" stroke="#15803d" strokeWidth="2.8" />
      </svg>
    ),
  },
  {
    id: 'diploma-scroll',
    size: 102,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="22" y="34" width="76" height="36" rx="12" fill="#fef9c3" stroke="#a16207" />
        <path d="M34 34V70M86 34V70" stroke="#ca8a04" />
        <path d="M54 40V76L60 71L66 76V40" fill="#fb7185" stroke="#be123c" />
        <circle cx="60" cy="50" r="9" fill="#fda4af" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'calculator',
    size: 90,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="26" y="18" width="58" height="84" rx="10" fill="#cbd5e1" stroke="#334155" />
        <rect x="35" y="28" width="40" height="18" rx="4" fill="#d1fae5" stroke="#065f46" />
        <circle cx="40" cy="60" r="4" fill="#fef08a" stroke="#475569" />
        <circle cx="55" cy="60" r="4" fill="#fef08a" stroke="#475569" />
        <circle cx="70" cy="60" r="4" fill="#fdba74" stroke="#475569" />
        <circle cx="40" cy="76" r="4" fill="#fef08a" stroke="#475569" />
        <circle cx="55" cy="76" r="4" fill="#fef08a" stroke="#475569" />
        <rect x="65" y="72" width="10" height="22" rx="4" fill="#93c5fd" stroke="#1d4ed8" />
        <circle cx="40" cy="90" r="4" fill="#fef08a" stroke="#475569" />
        <circle cx="55" cy="90" r="4" fill="#fef08a" stroke="#475569" />
      </svg>
    ),
  },
  {
    id: 'eyeglasses',
    size: 102,
    svg: (
      <svg viewBox="0 0 130 90" fill="none" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="38" cy="48" r="20" fill="#e0f2fe" stroke="#1e293b" />
        <circle cx="92" cy="48" r="20" fill="#e0f2fe" stroke="#1e293b" />
        <path d="M58 46C62 42 68 42 72 46" stroke="#1e293b" />
        <path d="M18 46L10 38M112 46L120 38" stroke="#1e293b" />
      </svg>
    ),
  },
  {
    id: 'globe',
    size: 96,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="60" cy="52" r="28" fill="#bae6fd" stroke="#0369a1" />
        <ellipse cx="60" cy="52" rx="13" ry="28" fill="#86efac" fillOpacity="0.65" stroke="#0f766e" />
        <path d="M32 52H88M42 96H78M60 80V96" stroke="#0369a1" />
        <path d="M32 28C46 18 76 20 88 34" stroke="#0284c7" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'exam-clipboard',
    size: 96,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="24" y="24" width="62" height="80" rx="8" fill="#fef3c7" stroke="#92400e" />
        <rect x="42" y="16" width="26" height="14" rx="4" fill="#94a3b8" stroke="#334155" />
        <path d="M36 46L42 52L52 40M58 48H74M36 66L42 72L52 60M58 68H74M38 86H72" stroke="#15803d" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'chemistry-flask',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M44 22H66M48 22V46L26 88C23 94 27 100 34 100H76C83 100 87 94 84 88L62 46V22" fill="#e0e7ff" stroke="#3730a3" />
        <path d="M33 76H77L84 88C87 94 83 100 76 100H34C27 100 23 94 26 88L33 76Z" fill="#5eead4" stroke="#0f766e" />
        <circle cx="50" cy="64" r="3.5" fill="#99f6e4" stroke="#0f766e" />
        <circle cx="62" cy="56" r="2.5" fill="#99f6e4" stroke="#0f766e" />
      </svg>
    ),
  },
  {
    id: 'microscope',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M34 96H86" stroke="#334155" strokeWidth="3" />
        <path d="M62 84C78 84 86 68 80 52" stroke="#0f766e" strokeWidth="3" />
        <rect x="44" y="24" width="16" height="40" rx="4" transform="rotate(24 52 44)" fill="#a5f3fc" stroke="#0369a1" />
        <path d="M36 78H66" stroke="#d97706" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'magnifying-glass',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.3" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="48" cy="48" r="24" fill="#bae6fd" stroke="#0369a1" />
        <path d="M38 40C42 35 50 34 56 37" stroke="#ffffff" strokeWidth="2.6" />
        <path d="M66 66L90 90" stroke="#92400e" strokeWidth="5" />
      </svg>
    ),
  },
  {
    id: 'protractor',
    size: 102,
    svg: (
      <svg viewBox="0 0 120 90" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M18 70A42 42 0 0 1 102 70Z" fill="#fde68a" stroke="#b45309" />
        <path d="M38 70A22 22 0 0 1 82 70Z" fill="#f4f7f6" stroke="#b45309" />
        <path d="M60 28V36M34 40L40 46M86 40L80 46" stroke="#92400e" />
      </svg>
    ),
  },
  {
    id: 'briefcase',
    size: 100,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M44 32V24C44 20 48 18 52 18H68C72 18 76 20 76 24V32" stroke="#78350f" />
        <rect x="20" y="32" width="80" height="58" rx="10" fill="#fed7aa" stroke="#9a3412" />
        <path d="M20 56H100" stroke="#9a3412" />
        <rect x="52" y="50" width="16" height="12" rx="3" fill="#fde047" stroke="#854d0e" />
      </svg>
    ),
  },
  {
    id: 'code-terminal',
    size: 104,
    svg: (
      <svg viewBox="0 0 120 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="18" y="20" width="84" height="62" rx="8" fill="#cbd5e1" stroke="#1e293b" />
        <path d="M18 34H102" stroke="#1e293b" />
        <path d="M34 48L46 56L34 64M54 64H74" stroke="#0f766e" strokeWidth="2.8" />
        <circle cx="28" cy="27" r="2.2" fill="#fb7185" />
        <circle cx="36" cy="27" r="2.2" fill="#fbbf24" />
        <circle cx="44" cy="27" r="2.2" fill="#34d399" />
      </svg>
    ),
  },
  {
    id: 'sticky-note',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M24 22H86V70L68 88H24V22Z" fill="#fef08a" stroke="#a16207" />
        <path d="M68 88V70H86" fill="#fde047" stroke="#a16207" />
        <path d="M36 42H74M36 56H64" stroke="#854d0e" />
      </svg>
    ),
  },
  {
    id: 'fountain-pen',
    size: 96,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M55 18L76 52L64 84H46L34 52L55 18Z" fill="#c7d2fe" stroke="#3730a3" />
        <path d="M55 18V50" stroke="#3730a3" />
        <circle cx="55" cy="54" r="4" fill="#fbbf24" stroke="#b45309" />
        <rect x="42" y="84" width="26" height="10" rx="3" fill="#fde68a" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'drafting-compass',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.3" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="55" cy="28" r="8" fill="#fca5a5" stroke="#991b1b" />
        <path d="M55 14V20M51 35L32 96M59 35L78 96" stroke="#334155" strokeWidth="2.6" />
        <path d="M38 66H72" stroke="#0369a1" />
      </svg>
    ),
  },
  {
    id: 'bar-chart',
    size: 100,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M22 22V88H98" stroke="#334155" strokeWidth="2.6" />
        <rect x="34" y="58" width="14" height="30" rx="3" fill="#93c5fd" stroke="#1d4ed8" />
        <rect x="56" y="42" width="14" height="46" rx="3" fill="#6ee7b7" stroke="#065f46" />
        <rect x="78" y="28" width="14" height="60" rx="3" fill="#fde68a" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'puzzle-piece',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 36H44C44 28 56 28 56 36H74V54C82 54 82 66 74 66V84H26V66C34 66 34 54 26 54V36Z" fill="#ddd6fe" stroke="#5b21b6" />
      </svg>
    ),
  },
  {
    id: 'a-plus-star',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M55 16L66 39L92 43L73 61L78 87L55 75L32 87L37 61L18 43L44 39L55 16Z" fill="#fde047" stroke="#b45309" />
        <path d="M48 62L55 44L62 62M50 57H60" stroke="#991b1b" strokeWidth="2.3" />
      </svg>
    ),
  },
  {
    id: 'project-folder',
    size: 100,
    svg: (
      <svg viewBox="0 0 120 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M18 30C18 25 22 22 27 22H46L54 32H96C101 32 104 35 104 40V78C104 83 101 86 96 86H26C21 86 18 83 18 78V30Z" fill="#bae6fd" stroke="#0369a1" />
        <path d="M24 44H98" stroke="#0369a1" />
      </svg>
    ),
  },
  {
    id: 'database-sql',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <ellipse cx="55" cy="30" rx="28" ry="11" fill="#99f6e4" stroke="#0f766e" />
        <path d="M27 30V78C27 84 40 89 55 89C70 89 83 84 83 78V30" fill="#ccfbf1" stroke="#0f766e" />
        <path d="M27 46C27 52 40 57 55 57C70 57 83 52 83 46M27 62C27 68 40 73 55 73C70 73 83 68 83 62" stroke="#0f766e" />
      </svg>
    ),
  },
  {
    id: 'palette',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M60 20C34 20 18 38 18 58C18 76 32 88 50 88C57 88 61 83 61 78C61 73 65 69 70 69H80C94 69 102 60 102 48C102 32 84 20 60 20Z" fill="#fef3c7" stroke="#92400e" />
        <circle cx="40" cy="48" r="5" fill="#fb7185" />
        <circle cx="56" cy="36" r="5" fill="#38bdf8" />
        <circle cx="76" cy="40" r="5" fill="#34d399" />
        <circle cx="84" cy="54" r="5" fill="#a78bfa" />
      </svg>
    ),
  },
  {
    id: 'checklist',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="22" y="20" width="66" height="72" rx="9" fill="#d1fae5" stroke="#065f46" />
        <path d="M35 40L41 46L51 34M58 42H76M35 60L41 66L51 54M58 62H76M35 78H74" stroke="#047857" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'career-rocket',
    size: 96,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M55 18C69 30 75 50 71 74H39C35 50 41 30 55 18Z" fill="#fecdd3" stroke="#be123c" />
        <circle cx="55" cy="48" r="8" fill="#bae6fd" stroke="#0369a1" />
        <path d="M39 62L25 76L38 78M71 62L85 76L72 78" fill="#fda4af" stroke="#be123c" />
        <path d="M47 74L55 96L63 74" fill="#fde047" stroke="#d97706" />
      </svg>
    ),
  },
  {
    id: 'highlighter',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M30 74L68 24L86 38L48 88L30 74Z" fill="#fef08a" stroke="#a16207" />
        <path d="M22 88L30 74L48 88L32 94L22 88Z" fill="#fda4af" stroke="#be123c" />
        <path d="M58 37L76 51" stroke="#ca8a04" />
      </svg>
    ),
  },
  {
    id: 'paperclip',
    size: 86,
    svg: (
      <svg viewBox="0 0 100 110" fill="none" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round">
        <path d="M68 38V74C68 85 59 94 48 94C37 94 28 85 28 74V32C28 23 35 16 44 16C53 16 60 23 60 32V70C60 76 55 80 50 80C45 80 40 76 40 70V38" stroke="#0284c7" />
      </svg>
    ),
  },
  {
    id: 'smartwatch',
    size: 90,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="36" y="16" width="28" height="18" rx="4" fill="#99f6e4" stroke="#0f766e" />
        <rect x="36" y="86" width="28" height="18" rx="4" fill="#99f6e4" stroke="#0f766e" />
        <rect x="28" y="34" width="44" height="52" rx="12" fill="#e2e8f0" stroke="#334155" />
        <path d="M50 48V60L58 66" stroke="#0f766e" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'abacus',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="20" y="24" width="80" height="62" rx="6" fill="#fef3c7" stroke="#92400e" />
        <path d="M20 44H100M20 66H100" stroke="#78350f" />
        <circle cx="38" cy="44" r="5" fill="#fb7185" stroke="#be123c" />
        <circle cx="52" cy="44" r="5" fill="#fb7185" stroke="#be123c" />
        <circle cx="80" cy="44" r="5" fill="#38bdf8" stroke="#0369a1" />
        <circle cx="44" cy="66" r="5" fill="#34d399" stroke="#065f46" />
        <circle cx="72" cy="66" r="5" fill="#fbbf24" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'easel-board',
    size: 100,
    svg: (
      <svg viewBox="0 0 120 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M60 16V24M44 78L32 102M76 78L88 102M60 78V98" stroke="#78350f" strokeWidth="2.5" />
        <rect x="24" y="24" width="72" height="54" rx="6" fill="#ecfdf5" stroke="#065f46" />
        <path d="M36 62L50 48L62 56L82 36" stroke="#10b981" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'flash-drive',
    size: 88,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="36" y="20" width="28" height="22" rx="3" fill="#e2e8f0" stroke="#475569" />
        <rect x="30" y="42" width="40" height="54" rx="8" fill="#bae6fd" stroke="#0369a1" />
        <path d="M44 28V34M56 28V34M42 64H58" stroke="#0369a1" />
      </svg>
    ),
  },
  {
    id: 'bookmark-ribbon',
    size: 84,
    svg: (
      <svg viewBox="0 0 90 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 20H64V92L45 76L26 92V20Z" fill="#fda4af" stroke="#be123c" />
        <path d="M45 34L48 42L56 42L50 47L52 55L45 50L38 55L40 47L34 42L42 42L45 34Z" fill="#fde047" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'keyboard',
    size: 108,
    svg: (
      <svg viewBox="0 0 130 90" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="14" y="22" width="102" height="50" rx="8" fill="#e0e7ff" stroke="#3730a3" />
        <path d="M26 36H34M42 36H50M58 36H66M74 36H82M90 36H104M26 48H38M46 48H54M62 48H70M78 48H86M94 48H104M38 60H92" stroke="#4338ca" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'gold-medal',
    size: 90,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M36 18L48 48H62L74 18" fill="#93c5fd" stroke="#1d4ed8" />
        <circle cx="55" cy="70" r="24" fill="#fde047" stroke="#b45309" />
        <circle cx="55" cy="70" r="15" fill="#fef08a" stroke="#ca8a04" />
      </svg>
    ),
  },
  {
    id: 'telescope',
    size: 102,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 54L86 28L94 46L34 70L26 54Z" fill="#c7d2fe" stroke="#3730a3" />
        <path d="M58 58L44 94M64 58L78 94M61 58V92" stroke="#475569" strokeWidth="2.5" />
      </svg>
    ),
  },
  {
    id: 'index-cards',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="28" y="24" width="68" height="48" rx="6" fill="#fed7aa" stroke="#9a3412" />
        <rect x="20" y="36" width="68" height="48" rx="6" fill="#d1fae5" stroke="#065f46" />
        <path d="M32 52H74M32 64H62" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'cloud-sync',
    size: 100,
    svg: (
      <svg viewBox="0 0 120 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M36 74H86C95 74 102 67 102 58C102 50 96 43 88 42C85 29 73 20 59 20C44 20 32 31 31 45C23 47 18 53 18 60C18 68 26 74 36 74Z" fill="#bae6fd" stroke="#0369a1" />
        <path d="M48 56L58 64L74 46" stroke="#0f766e" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'study-bell',
    size: 90,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M55 22C40 22 30 34 30 49V66L22 76H88L80 66V49C80 34 70 22 55 22Z" fill="#fde68a" stroke="#b45309" />
        <path d="M47 76C47 82 50.5 86 55 86C59.5 86 63 82 63 76" fill="#fbbf24" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'debug-beetle',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <ellipse cx="55" cy="58" rx="20" ry="26" fill="#fecdd3" stroke="#be123c" />
        <path d="M41 38C41 30 69 30 69 38" fill="#fda4af" stroke="#be123c" />
        <path d="M55 40V84M35 50H23M35 62H21M37 74H25M75 50H87M75 62H89M73 74H85" stroke="#9f1239" />
      </svg>
    ),
  },
  {
    id: 'academic-shield',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M55 18L88 30V58C88 78 73 94 55 102C37 94 22 78 22 58V30L55 18Z" fill="#a7f3d0" stroke="#065f46" />
        <path d="M42 58L51 67L70 46" stroke="#047857" strokeWidth="2.8" />
      </svg>
    ),
  },
  {
    id: 'pushpin',
    size: 84,
    svg: (
      <svg viewBox="0 0 100 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M36 22H64L59 48L72 60H28L41 48L36 22Z" fill="#fda4af" stroke="#be123c" />
        <path d="M50 60V92" stroke="#475569" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'wireless-mouse',
    size: 86,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="28" y="20" width="44" height="76" rx="22" fill="#e0f2fe" stroke="#0369a1" />
        <path d="M50 20V50M28 50H72" stroke="#0369a1" />
        <rect x="46" y="30" width="8" height="14" rx="4" fill="#38bdf8" />
      </svg>
    ),
  },
  {
    id: 'coffee-togo',
    size: 90,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 36H74L68 98H32L26 36Z" fill="#fef3c7" stroke="#92400e" />
        <path d="M22 30H78L74 36H26L22 30ZM32 22H68L71 30H29L32 22Z" fill="#e2e8f0" stroke="#475569" />
        <path d="M29 54H71L69 76H31L29 54Z" fill="#6ee7b7" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'desk-calendar',
    size: 96,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="20" y="26" width="70" height="64" rx="8" fill="#ffffff" stroke="#334155" />
        <path d="M20 42H90" stroke="#be123c" />
        <rect x="20" y="26" width="70" height="16" rx="6" fill="#fda4af" stroke="#be123c" />
        <path d="M38 18V32M72 18V32M34 56H44M52 56H62M70 56H78M34 72H44M52 72H62" stroke="#475569" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'pie-chart',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="55" cy="55" r="32" fill="#bae6fd" stroke="#0369a1" />
        <path d="M55 55V23A32 32 0 0 1 87 55Z" fill="#fde047" stroke="#b45309" />
        <path d="M55 55H87A32 32 0 0 1 64 85Z" fill="#6ee7b7" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'graph-nodes',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M34 34L84 28M34 34L44 82M84 28L88 78M44 82L88 78M34 34L88 78" stroke="#64748b" />
        <circle cx="34" cy="34" r="10" fill="#c4b5fd" stroke="#5b21b6" />
        <circle cx="84" cy="28" r="9" fill="#99f6e4" stroke="#0f766e" />
        <circle cx="44" cy="82" r="9" fill="#fde68a" stroke="#b45309" />
        <circle cx="88" cy="78" r="10" fill="#bae6fd" stroke="#0369a1" />
      </svg>
    ),
  },
  {
    id: 'binary-tree',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M60 28L36 58M60 28L84 58M36 58L22 86M36 58L50 86M84 58L98 86" stroke="#334155" />
        <circle cx="60" cy="24" r="9" fill="#6ee7b7" stroke="#065f46" />
        <circle cx="36" cy="58" r="8" fill="#bae6fd" stroke="#0369a1" />
        <circle cx="84" cy="58" r="8" fill="#bae6fd" stroke="#0369a1" />
        <circle cx="22" cy="86" r="7" fill="#fde68a" stroke="#b45309" />
        <circle cx="50" cy="86" r="7" fill="#fde68a" stroke="#b45309" />
        <circle cx="98" cy="86" r="7" fill="#fde68a" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'curly-braces',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 100" fill="none" strokeWidth="3.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M40 20C32 20 30 25 30 32V42C30 47 24 50 20 50C24 50 30 53 30 58V68C30 75 32 80 40 80" stroke="#5b21b6" />
        <path d="M70 20C78 20 80 25 80 32V42C80 47 86 50 90 50C86 50 80 53 80 58V68C80 75 78 80 70 80" stroke="#0f766e" />
        <circle cx="55" cy="50" r="4.5" fill="#f59e0b" stroke="none" />
      </svg>
    ),
  },
  {
    id: 'pink-eraser',
    size: 88,
    svg: (
      <svg viewBox="0 0 110 90" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M20 56L54 22L86 44L52 78L20 56Z" fill="#fda4af" stroke="#be123c" />
        <path d="M38 38L70 60" stroke="#0369a1" />
        <path d="M20 56L38 38L70 60L52 78L20 56Z" fill="#bae6fd" stroke="#0369a1" />
      </svg>
    ),
  },
  {
    id: 'scissors',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="32" cy="76" r="11" fill="#99f6e4" stroke="#0f766e" />
        <circle cx="72" cy="76" r="11" fill="#99f6e4" stroke="#0f766e" />
        <path d="M39 67L74 22M65 67L30 22" stroke="#475569" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'student-id',
    size: 96,
    svg: (
      <svg viewBox="0 0 120 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="18" y="24" width="84" height="56" rx="8" fill="#ecfdf5" stroke="#065f46" />
        <circle cx="40" cy="48" r="10" fill="#fde68a" stroke="#b45309" />
        <path d="M28 68C32 61 48 61 52 68M62 42H90M62 54H86M62 66H78" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'hourglass',
    size: 86,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 20H74M26 100H74" stroke="#334155" strokeWidth="3" />
        <path d="M32 20V38C32 50 50 56 50 60C50 64 32 70 32 82V100H68V82C68 70 50 64 50 60C50 56 68 50 68 38V20H32Z" fill="#fef3c7" stroke="#b45309" />
        <path d="M38 88H62L66 100H34L38 88Z" fill="#fbbf24" />
      </svg>
    ),
  },
  {
    id: 'megaphone',
    size: 94,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M24 48L82 26V80L24 58V48Z" fill="#fed7aa" stroke="#9a3412" />
        <path d="M38 63L44 88H56L50 67" fill="#fca5a5" stroke="#be123c" />
        <path d="M92 42L102 38M94 54H106M92 66L102 70" stroke="#f59e0b" strokeWidth="2.4" />
      </svg>
    ),
  },
  {
    id: 'stack-blocks',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="26" y="72" width="58" height="18" rx="4" fill="#bae6fd" stroke="#0369a1" />
        <rect x="26" y="48" width="58" height="18" rx="4" fill="#a7f3d0" stroke="#065f46" />
        <rect x="30" y="22" width="58" height="18" rx="4" transform="rotate(-6 59 31)" fill="#fde68a" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'paper-sheets',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="30" y="20" width="56" height="68" rx="6" fill="#e2e8f0" stroke="#475569" />
        <rect x="22" y="28" width="56" height="68" rx="6" fill="#ffffff" stroke="#0f766e" />
        <path d="M32 44H68M32 58H68M32 72H56" stroke="#14b8a6" />
      </svg>
    ),
  },
  {
    id: 'sharpener',
    size: 86,
    svg: (
      <svg viewBox="0 0 100 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M24 26H76C70 42 70 58 76 74H24C30 58 30 42 24 26Z" fill="#fde047" stroke="#a16207" />
        <rect x="44" y="34" width="12" height="32" rx="3" fill="#cbd5e1" stroke="#475569" />
        <circle cx="50" cy="50" r="2.5" fill="#475569" />
      </svg>
    ),
  },
  {
    id: 'open-spiral',
    size: 102,
    svg: (
      <svg viewBox="0 0 120 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="18" y="24" width="84" height="58" rx="6" fill="#fef9c3" stroke="#854d0e" />
        <path d="M60 24V82M28 40H50M28 54H50M70 40H92M70 54H92" stroke="#ca8a04" />
        <path d="M56 34H64M56 48H64M56 62H64M56 74H64" stroke="#334155" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'award-ribbon',
    size: 88,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M38 66L30 100L50 90L70 100L62 66" fill="#c4b5fd" stroke="#5b21b6" />
        <circle cx="50" cy="44" r="24" fill="#fde047" stroke="#b45309" />
        <path d="M50 30L54 40H64L56 46L59 56L50 50L41 56L44 46L36 40H46L50 30Z" fill="#fb7185" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'clipboard-pen',
    size: 96,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="20" y="24" width="58" height="72" rx="7" fill="#ccfbf1" stroke="#0f766e" />
        <rect x="38" y="16" width="22" height="12" rx="4" fill="#94a3b8" stroke="#334155" />
        <path d="M32 46H66M32 60H66M32 74H54" stroke="#0f766e" />
        <path d="M88 32L98 32L98 82L93 92L88 82Z" fill="#fde047" stroke="#b45309" />
      </svg>
    ),
  },
  {
    id: 'set-square',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M22 86V22L86 86H22Z" fill="#a7f3d0" stroke="#065f46" />
        <path d="M36 72V50L58 72H36Z" fill="#f4f7f6" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'ring-binder',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="24" y="20" width="62" height="72" rx="7" fill="#bae6fd" stroke="#0369a1" />
        <path d="M38 20V92" stroke="#0369a1" />
        <circle cx="56" cy="52" r="10" fill="#fef3c7" stroke="#b45309" />
        <path d="M18 34H30M18 56H30M18 78H30" stroke="#334155" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'gold-key',
    size: 92,
    svg: (
      <svg viewBox="0 0 120 90" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="36" cy="45" r="16" fill="#fde047" stroke="#b45309" />
        <circle cx="36" cy="45" r="6" fill="#f4f7f6" stroke="#b45309" />
        <path d="M52 45H100M82 45V58M94 45V55" stroke="#b45309" strokeWidth="3" />
      </svg>
    ),
  },
  {
    id: 'magnet',
    size: 88,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M28 32V60C28 76 40 88 55 88C70 88 82 76 82 60V32H66V60C66 67 61 72 55 72C49 72 44 67 44 60V32H28Z" fill="#fda4af" stroke="#be123c" />
        <path d="M28 32H44V44H28ZM66 32H82V44H66Z" fill="#e2e8f0" stroke="#475569" />
      </svg>
    ),
  },
  {
    id: 'target-goal',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="55" cy="55" r="32" fill="#fecdd3" stroke="#be123c" />
        <circle cx="55" cy="55" r="20" fill="#ffffff" stroke="#be123c" />
        <circle cx="55" cy="55" r="9" fill="#fb7185" stroke="#9f1239" />
        <path d="M62 48L88 22M80 22H88V30" stroke="#0f766e" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'stopwatch',
    size: 88,
    svg: (
      <svg viewBox="0 0 110 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M46 18H64M55 18V26M78 34L86 28" stroke="#334155" strokeWidth="2.6" />
        <circle cx="55" cy="64" r="30" fill="#d1fae5" stroke="#065f46" />
        <path d="M55 46V64L68 70" stroke="#047857" strokeWidth="2.6" />
      </svg>
    ),
  },
  {
    id: 'paintbrush',
    size: 94,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M36 66L76 22C80 18 86 22 82 28L46 74L36 66Z" fill="#fde68a" stroke="#92400e" />
        <path d="M22 86C22 74 30 68 38 68C44 68 48 73 48 78C48 86 38 92 22 86Z" fill="#fb7185" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'code-tags',
    size: 98,
    svg: (
      <svg viewBox="0 0 120 90" fill="none" strokeWidth="2.8" strokeLinecap="round" strokeLinejoin="round">
        <path d="M38 26L18 45L38 64" stroke="#0f766e" />
        <path d="M82 26L102 45L82 64" stroke="#0369a1" />
        <path d="M68 20L52 70" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'save-disk',
    size: 88,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M22 22H76L88 34V88H22V22Z" fill="#bae6fd" stroke="#0369a1" />
        <rect x="34" y="22" width="32" height="22" rx="2" fill="#e2e8f0" stroke="#475569" />
        <rect x="32" y="58" width="46" height="30" rx="3" fill="#ffffff" stroke="#0369a1" />
      </svg>
    ),
  },
  {
    id: 'brain-idea',
    size: 94,
    svg: (
      <svg viewBox="0 0 120 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M58 26C44 22 30 32 32 46C22 50 22 66 32 72C34 84 48 88 58 82V26Z" fill="#fecdd3" stroke="#be123c" />
        <path d="M62 26C76 22 90 32 88 46C98 50 98 66 88 72C86 84 72 88 62 82V26Z" fill="#fda4af" stroke="#be123c" />
      </svg>
    ),
  },
  {
    id: 'feather-quill',
    size: 96,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M86 20C58 24 38 44 30 78L22 92L38 84C68 74 84 52 86 20Z" fill="#ddd6fe" stroke="#5b21b6" />
        <path d="M24 90L74 34" stroke="#4c1d95" />
      </svg>
    ),
  },
  {
    id: 'compass-rose',
    size: 92,
    svg: (
      <svg viewBox="0 0 110 110" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="55" cy="55" r="32" fill="#ccfbf1" stroke="#0f766e" />
        <path d="M55 30L64 55L55 80L46 55L55 30Z" fill="#fde047" stroke="#b45309" />
        <circle cx="55" cy="55" r="4" fill="#0f766e" />
      </svg>
    ),
  },
  {
    id: 'link-chain',
    size: 92,
    svg: (
      <svg viewBox="0 0 120 90" fill="none" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round">
        <rect x="18" y="30" width="44" height="28" rx="14" fill="#e0e7ff" stroke="#4338ca" />
        <rect x="58" y="30" width="44" height="28" rx="14" fill="#d1fae5" stroke="#065f46" />
      </svg>
    ),
  },
  {
    id: 'lecture-mic',
    size: 88,
    svg: (
      <svg viewBox="0 0 100 120" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="38" y="20" width="24" height="42" rx="12" fill="#fed7aa" stroke="#9a3412" />
        <path d="M28 52C28 66 38 76 50 76C62 76 72 66 72 52M50 76V96M36 96H64" stroke="#475569" strokeWidth="2.5" />
      </svg>
    ),
  },
  {
    id: 'tea-cup',
    size: 90,
    svg: (
      <svg viewBox="0 0 110 100" fill="none" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M26 42H74V62C74 74 64 82 50 82C36 82 26 74 26 62V42Z" fill="#a7f3d0" stroke="#065f46" />
        <path d="M74 48H82C87 48 90 51 90 56C90 61 87 64 82 64H74M20 84H80" stroke="#065f46" />
        <path d="M40 32C40 27 45 25 45 20M56 32C56 27 61 25 61 20" stroke="#10b981" />
      </svg>
    ),
  },
];

function shuffleCopy(items) {
  const arr = [...items];
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

/**
 * Generates organically scattered (non-grid, non-aligned) positions across the full
 * viewport using Mitchell's best-candidate sampling so doodles neither form lines
 * nor pile on top of each other.
 */
function generateOrganicPositions(count, isInner) {
  const minX = 1.5;
  const maxX = isInner ? 94 : 90;
  const minY = 5.5;
  const maxY = isInner ? 91 : 88;
  const candidateTrials = 40;
  const placed = [];

  for (let i = 0; i < count; i++) {
    let bestCandidate = null;
    let bestMinDistSq = -1;

    for (let t = 0; t < candidateTrials; t++) {
      const cx = minX + Math.random() * (maxX - minX);
      const cy = minY + Math.random() * (maxY - minY);

      if (placed.length === 0) {
        bestCandidate = { x: cx, y: cy };
        break;
      }

      let nearestDistSq = Infinity;
      for (const p of placed) {
        // Weight x by ~1.6 to reflect typical desktop widescreen aspect ratio
        const dx = (cx - p.x) * 1.6;
        const dy = cy - p.y;
        const dSq = dx * dx + dy * dy;
        if (dSq < nearestDistSq) {
          nearestDistSq = dSq;
        }
      }

      if (nearestDistSq > bestMinDistSq) {
        bestMinDistSq = nearestDistSq;
        bestCandidate = { x: cx, y: cy };
      }
    }

    placed.push(bestCandidate);
  }

  return placed;
}

export default function StudyDoodleBackground({ variant = 'auth' }) {
  const isInner = variant === 'inner';
  const isLanding = variant === 'landing';
  const backdropRef = useRef(null);
  const itemRefs = useRef([]);

  const placedDoodles = useMemo(() => {
    const count = isInner || isLanding ? DOODLE_ITEMS.length : 45;
    const doodles = shuffleCopy(DOODLE_ITEMS).slice(0, count);
    const positions = generateOrganicPositions(count, isInner || isLanding);
    const sizeScale = isLanding ? 0.42 : isInner ? 0.52 : 0.92;

    return doodles.map((doodle, idx) => {
      const pos = positions[idx];
      const rotate = Math.round((Math.random() - 0.5) * 44);
      const scale = (0.85 + Math.random() * 0.28).toFixed(2);
      const width = Math.round(doodle.size * sizeScale);

      return {
        ...doodle,
        xPct: pos.x,
        yPct: pos.y,
        width,
        style: {
          left: `${pos.x.toFixed(1)}%`,
          top: `${pos.y.toFixed(1)}%`,
          width: `${width}px`,
          transform: `rotate(${rotate}deg) scale(${scale})`,
        },
      };
    });
  }, [isInner, isLanding]);

  useEffect(() => {
    const prefersReducedMotion =
      typeof window !== 'undefined' &&
      window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (prefersReducedMotion) return undefined;

    const radius = isInner || isLanding ? 260 : 280;
    const maxZoomBoost = isInner || isLanding ? 1.25 : 0.85;
    let rafId = null;
    let pointerX = -9999;
    let pointerY = -9999;

    const resetBubbles = () => {
      if (backdropRef.current) {
        backdropRef.current.style.setProperty('--bubble-opacity', '0');
      }
      for (const el of itemRefs.current) {
        if (!el) continue;
        el.style.transform = '';
        el.style.filter = '';
        if (el.parentElement) {
          el.parentElement.style.opacity = '';
          el.parentElement.style.zIndex = '';
        }
      }
    };

    const applyBubbleFrame = () => {
      rafId = null;
      if (pointerX < -1000 || pointerY < -1000) {
        resetBubbles();
        return;
      }

      const vw = window.innerWidth;
      const vh = window.innerHeight;
      const baseOpacity = isInner || isLanding ? 0.30 : 0.45;

      if (backdropRef.current) {
        backdropRef.current.style.setProperty('--mx', `${pointerX}px`);
        backdropRef.current.style.setProperty('--my', `${pointerY}px`);
        backdropRef.current.style.setProperty('--bubble-opacity', '1');
      }

      placedDoodles.forEach((doodle, idx) => {
        const el = itemRefs.current[idx];
        if (!el) return;
        const outer = el.parentElement;

        const cx = (doodle.xPct / 100) * vw + doodle.width * 0.5;
        const cy = (doodle.yPct / 100) * vh + doodle.width * 0.5;
        const dx = cx - pointerX;
        const dy = cy - pointerY;
        const dist = Math.hypot(dx, dy);

        if (dist >= radius) {
          el.style.transform = '';
          el.style.filter = '';
          if (outer) {
            outer.style.opacity = '';
            outer.style.zIndex = '';
          }
          return;
        }

        // Smooth cosine bell-curve falloff so edges transition seamlessly
        const t = dist / radius;
        const strength = 0.5 * (1 + Math.cos(Math.PI * t));
        const zoom = 1 + strength * maxZoomBoost;
        const push = dist > 1 ? strength * 24 : 0;
        const pushX = dist > 1 ? (dx / dist) * push : 0;
        const pushY = dist > 1 ? (dy / dist) * push : 0;

        el.style.transform = `translate3d(${pushX.toFixed(1)}px, ${pushY.toFixed(1)}px, 0) scale(${zoom.toFixed(3)})`;
        el.style.filter = `drop-shadow(0 ${(6 + strength * 12).toFixed(1)}px ${(12 + strength * 12).toFixed(1)}px rgba(15, 61, 50, ${(0.08 + strength * 0.22).toFixed(2)}))`;
        if (outer) {
          outer.style.opacity = Math.min(0.96, baseOpacity + strength * 0.65).toFixed(2);
          outer.style.zIndex = strength > 0.35 ? '2' : '';
        }
      });
    };

    const handlePointerMove = (e) => {
      pointerX = e.clientX;
      pointerY = e.clientY;
      if (rafId === null) {
        rafId = window.requestAnimationFrame(applyBubbleFrame);
      }
    };

    const handlePointerLeave = () => {
      pointerX = -9999;
      pointerY = -9999;
      if (rafId !== null) {
        window.cancelAnimationFrame(rafId);
        rafId = null;
      }
      resetBubbles();
    };

    window.addEventListener('pointermove', handlePointerMove, { passive: true });
    document.addEventListener('mouseleave', handlePointerLeave);
    window.addEventListener('blur', handlePointerLeave);

    return () => {
      if (rafId !== null) window.cancelAnimationFrame(rafId);
      window.removeEventListener('pointermove', handlePointerMove);
      document.removeEventListener('mouseleave', handlePointerLeave);
      window.removeEventListener('blur', handlePointerLeave);
    };
  }, [placedDoodles, isInner, isLanding]);

  const variantClass = isInner
    ? 'auth-doodle-backdrop--inner'
    : isLanding
      ? 'auth-doodle-backdrop--landing'
      : '';

  return (
    <div
      ref={backdropRef}
      className={`auth-doodle-backdrop ${variantClass}`}
      aria-hidden="true"
    >
      <div className="auth-doodle-bubble-lens" />
      {placedDoodles.map((item, idx) => (
        <div key={item.id} className="auth-doodle" style={item.style}>
          <div
            ref={(node) => {
              itemRefs.current[idx] = node;
            }}
            className="auth-doodle-bubble-item"
          >
            {item.svg}
          </div>
        </div>
      ))}
    </div>
  );
}
