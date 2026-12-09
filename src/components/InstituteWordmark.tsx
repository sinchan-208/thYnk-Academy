import React from 'react';

interface InstituteWordmarkProps {
  className?: string;
}

export const InstituteWordmark: React.FC<InstituteWordmarkProps> = ({ className = '' }) => {
  return (
    <span className={className}>
      <span className="font-institute font-bold tracking-tight">thYnk.</span>{' '}
      <span className="font-display font-bold tracking-tight">Academy</span>
    </span>
  );
};
