import type {CSSProperties} from 'react';

type AppIconA1Props = {
  className?: string;
  size?: number | string;
  style?: CSSProperties;
  title?: string;
};

export default function AppIconA1({
  className,
  size = 512,
  style,
  title = 'Pianisticism app icon',
}: AppIconA1Props) {
  const iconStyle: CSSProperties = {
    width: size,
    height: size,
    ...style,
  };

  return (
    <svg
      className={className}
      style={iconStyle}
      viewBox="0 0 128 128"
      role="img"
      aria-label={title}
      xmlns="http://www.w3.org/2000/svg">
      <rect width="128" height="128" fill="#DCEFE8" />
      <path
        fill="#F3CF69"
        d="M90 21C95.52 21 100 25.48 100 31C100 36.52 95.52 41 90 41C84.48 41 80 36.52 80 31C80 25.48 84.48 21 90 21Z"
      />
      <path
        fill="#2F6F6A"
        d="M44 24H84Q108 24 108 48V86Q108 110 84 110H44Q20 110 20 86V48Q20 24 44 24Z"
      />
      <path
        fill="#FFFAF0"
        d="M37 29C47 26 55 28 64 35C73 28 81 26 91 29V72C81 69 73 71 64 78C55 71 47 69 37 72Z"
      />
      <path
        fill="none"
        stroke="#B8A66D"
        strokeWidth="3"
        d="M64 35V78"
      />
      <path
        fill="none"
        stroke="#2F6F6A"
        strokeWidth="4"
        strokeLinecap="round"
        d="M46 47H56M46 57H57M72 47H84M72 57H82"
      />
      <path
        fill="#17202C"
        d="M33 65H95Q108 65 108 78V94Q108 107 95 107H33Q20 107 20 94V78Q20 65 33 65Z"
      />
      <path
        fill="#FFFAF0"
        d="M28 75H34Q36 75 36 77V100Q36 102 34 102H28Q26 102 26 100V77Q26 75 28 75ZM39 75H45Q47 75 47 77V100Q47 102 45 102H39Q37 102 37 100V77Q37 75 39 75ZM50 75H56Q58 75 58 77V100Q58 102 56 102H50Q48 102 48 100V77Q48 75 50 75ZM61 75H67Q69 75 69 77V100Q69 102 67 102H61Q59 102 59 100V77Q59 75 61 75ZM72 75H78Q80 75 80 77V100Q80 102 78 102H72Q70 102 70 100V77Q70 75 72 75ZM83 75H89Q91 75 91 77V100Q91 102 89 102H83Q81 102 81 100V77Q81 75 83 75ZM94 75H100Q102 75 102 77V100Q102 102 100 102H94Q92 102 92 100V77Q92 75 94 75Z"
      />
      <path
        fill="#17202C"
        d="M35 70H38Q40 70 40 72V86Q40 88 38 88H35Q33 88 33 86V72Q33 70 35 70ZM46 70H49Q51 70 51 72V86Q51 88 49 88H46Q44 88 44 86V72Q44 70 46 70ZM68 70H71Q73 70 73 72V86Q73 88 71 88H68Q66 88 66 86V72Q66 70 68 70ZM79 70H82Q84 70 84 72V86Q84 88 82 88H79Q77 88 77 86V72Q77 70 79 70ZM90 70H93Q95 70 95 72V86Q95 88 93 88H90Q88 88 88 86V72Q88 70 90 70Z"
      />
      <path
        fill="#CF5B50"
        d="M92 26C96.97 26 101 30.03 101 35C101 39.97 96.97 44 92 44C87.03 44 83 39.97 83 35C83 30.03 87.03 26 92 26Z"
      />
      <path
        fill="none"
        stroke="#FFFAF0"
        strokeWidth="3.4"
        strokeLinecap="round"
        strokeLinejoin="round"
        d="M88 35L91 38L98 30"
      />
    </svg>
  );
}
