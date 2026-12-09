import React from 'react';

interface AcademicEmblemProps {
  size?: number;
  animated?: boolean;
  variant?: 'light' | 'dark';
  className?: string;
}

export const AcademicEmblem: React.FC<AcademicEmblemProps> = ({
  size = 40,
  animated = false,
  variant = 'dark',
  className = '',
}) => {
  const outerStroke = variant === 'light' ? '#fffae5' : '#cd0046';
  const innerStroke = variant === 'light' ? '#FFFFFF' : '#9e0036';
  const accentFill = variant === 'light' ? '#FFFFFF' : '#cd0046';

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 80 80"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      className={`${animated ? 'animate-emblem-scale' : ''} ${className}`}
    >
      {/* Geometric Hexagonal Shield */}
      <path
        d="M40 6L69 22.5V57.5L40 74L11 57.5V22.5L40 6Z"
        stroke={outerStroke}
        strokeWidth="3.5"
        strokeLinejoin="round"
        className={animated ? 'animate-emblem-draw' : ''}
      />
      {/* Geometric Apex Prism / A-Frame */}
      <path
        d="M40 19L58 55H22L40 19Z"
        stroke={innerStroke}
        strokeWidth="3.2"
        strokeLinejoin="round"
        className={animated ? 'animate-emblem-draw' : ''}
      />
      {/* Crossbar */}
      <path
        d="M30 45H50"
        stroke={outerStroke}
        strokeWidth="3.2"
        strokeLinecap="round"
        className={animated ? 'animate-emblem-draw' : ''}
      />
      {/* Zenith Node */}
      <circle cx="40" cy="33" r="3.5" fill={accentFill} />
    </svg>
  );
};
