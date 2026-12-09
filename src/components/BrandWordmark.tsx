import React from 'react';
import { INSTITUTE_NAME } from '../config/institute';

interface BrandWordmarkProps {
  variant?: 'light' | 'dark';
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

/**
 * Renders the institute title ("thYnk. Academy") matching the attached logo's
 * hand-drawn rounded display face (DynaPuff) for "thYnk." and casual brush
 * script (Caveat) for "Academy".
 */
export const BrandWordmark: React.FC<BrandWordmarkProps> = ({
  variant = 'dark',
  size = 'md',
  className = '',
}) => {
  const parts = INSTITUTE_NAME.split(' ');
  const primaryWord = parts[0] ?? 'thYnk.';
  const secondaryWord = parts.slice(1).join(' ') || 'Academy';

  const primarySize =
    size === 'lg'
      ? 'text-3xl sm:text-4xl'
      : size === 'md'
      ? 'text-xl sm:text-2xl'
      : 'text-base sm:text-lg';

  const secondarySize =
    size === 'lg'
      ? 'text-3xl sm:text-4xl'
      : size === 'md'
      ? 'text-2xl sm:text-[26px]'
      : 'text-lg sm:text-xl';

  const yIndex = primaryWord.indexOf('Y');

  return (
    <span className={`inline-flex items-baseline gap-1.5 leading-none ${className}`}>
      <span
        className={`font-display font-bold tracking-tight ${primarySize} ${
          variant === 'light' ? 'text-white' : 'text-[#1c1646]'
        }`}
      >
        {yIndex >= 0 ? (
          <>
            {primaryWord.slice(0, yIndex)}
            <span className={variant === 'light' ? 'text-[#fffae5]' : 'text-[#cd0046]'}>
              {primaryWord[yIndex]}
            </span>
            {primaryWord.slice(yIndex + 1)}
          </>
        ) : (
          primaryWord
        )}
      </span>
      <span
        className={`font-brand-script font-bold leading-none ${secondarySize} ${
          variant === 'light' ? 'text-[#fffae5]' : 'text-[#cd0046]'
        }`}
      >
        {secondaryWord}
      </span>
    </span>
  );
};
