import type { Problem, Quota } from '@/lib/types';

export const PROBLEM: Problem = {
  slug: 'two-sum',
  title: 'Two Sum',
  difficulty: 'EASY',
  description: 'Find two numbers.',
  constraints: '2 <= n',
  examples: 'Input: [2,7]',
};

export const QUOTA: Quota = {
  hintsRemaining: 10,
  hintsLimit: 10,
  codeChecksRemaining: 3,
  codeChecksLimit: 3,
  resetsAt: '2030-01-02T00:00:00Z',
};
