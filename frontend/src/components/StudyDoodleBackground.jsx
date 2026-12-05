import { useMemo } from 'react';

/**
 * 20 distinct, stylish duotone SVG doodles (no repeats) representing college,
 * study, books, and placement prep. Placed across the entire page—including
 * above, below, and around the auth card—using a randomized full-page grid.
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
];

// 20 full-page non-overlapping grid cells (5 columns x 4 rows), including top & bottom bands
const FULL_PAGE_SLOTS = [
  // Top row (above the centered card)
  { x: 5, y: 7 },
  { x: 24, y: 6 },
  { x: 46, y: 5 },
  { x: 67, y: 6 },
  { x: 86, y: 8 },
  // Upper-mid row
  { x: 4, y: 31 },
  { x: 22, y: 29 },
  { x: 47, y: 27 },
  { x: 70, y: 30 },
  { x: 88, y: 32 },
  // Lower-mid row
  { x: 5, y: 57 },
  { x: 23, y: 58 },
  { x: 48, y: 56 },
  { x: 71, y: 59 },
  { x: 87, y: 57 },
  // Bottom row (below the centered card)
  { x: 6, y: 82 },
  { x: 25, y: 84 },
  { x: 47, y: 85 },
  { x: 68, y: 84 },
  { x: 86, y: 82 },
];

function shuffleCopy(items) {
  const arr = [...items];
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

export default function StudyDoodleBackground() {
  const placedDoodles = useMemo(() => {
    const shuffledDoodles = shuffleCopy(DOODLE_ITEMS);
    const shuffledSlots = shuffleCopy(FULL_PAGE_SLOTS);

    return shuffledDoodles.map((doodle, idx) => {
      const slot = shuffledSlots[idx];
      const jitterX = (Math.random() - 0.5) * 6;
      const jitterY = (Math.random() - 0.5) * 5;
      const rotate = Math.round((Math.random() - 0.5) * 32);
      const scale = (0.88 + Math.random() * 0.24).toFixed(2);

      return {
        ...doodle,
        style: {
          left: `${Math.max(2, Math.min(90, slot.x + jitterX)).toFixed(1)}%`,
          top: `${Math.max(4, Math.min(88, slot.y + jitterY)).toFixed(1)}%`,
          width: `${doodle.size}px`,
          transform: `rotate(${rotate}deg) scale(${scale})`,
        },
      };
    });
  }, []);

  return (
    <div className="auth-doodle-backdrop" aria-hidden="true">
      {placedDoodles.map((item) => (
        <div key={item.id} className="auth-doodle" style={item.style}>
          {item.svg}
        </div>
      ))}
    </div>
  );
}
