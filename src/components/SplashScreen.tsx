import React, { useEffect } from 'react';
import { INSTITUTE_SUBTITLE } from '../config/institute';
import { AcademicEmblem } from './AcademicEmblem';
import { InstituteWordmark } from './InstituteWordmark';

interface SplashScreenProps {
  onComplete: () => void;
}

export const SplashScreen: React.FC<SplashScreenProps> = ({ onComplete }) => {
  useEffect(() => {
    const timer = window.setTimeout(() => {
      onComplete();
    }, 2200);
    return () => window.clearTimeout(timer);
  }, [onComplete]);

  return (
    <div
      data-testid="splash-screen"
      className="fixed inset-0 z-50 flex flex-col items-center justify-center bg-[#cd0046] px-6 text-white select-none"
    >
      <div className="flex flex-col items-center text-center max-w-sm">
        <div className="mb-6 flex h-24 w-24 items-center justify-center rounded-3xl bg-[#fffae5]/15 ring-1 ring-[#fffae5]/35">
          <AcademicEmblem size={64} animated variant="light" />
        </div>

        <h1 className="animate-splash-text text-3xl sm:text-4xl text-white">
          <InstituteWordmark />
        </h1>
        <p className="animate-splash-sub mt-2 text-sm font-semibold tracking-wider text-[#fffae5]">
          {INSTITUTE_SUBTITLE}
        </p>

        <div className="mt-10 h-1 w-32 overflow-hidden rounded-full bg-[#fffae5]/25">
          <div className="h-full w-full origin-left bg-[#fffae5] animate-[splashProgress_2.1s_cubic-bezier(0.16,1,0.3,1)_forwards]" />
        </div>
      </div>

      <button
        type="button"
        onClick={onComplete}
        className="mt-12 text-xs font-semibold text-[#fffae5] hover:text-white transition-colors min-h-[44px] px-4"
      >
        Continue to Login
      </button>

      <style>{`
        @keyframes splashProgress {
          0% { transform: scaleX(0); }
          100% { transform: scaleX(1); }
        }
      `}</style>
    </div>
  );
};
