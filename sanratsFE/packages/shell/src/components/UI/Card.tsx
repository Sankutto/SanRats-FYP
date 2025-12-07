import React from 'react';
import { cn } from '@sanrats/utils';

interface CardProps {
  children: React.ReactNode;
  className?: string;
  padding?: boolean;
}

const Card: React.FC<CardProps> = ({ children, className, padding = true }) => {
  return (
    <div
      className={cn(
        'bg-white rounded-lg shadow-soft border border-gray-200',
        padding && 'p-6',
        className
      )}
    >
      {children}
    </div>
  );
};

export default Card;
