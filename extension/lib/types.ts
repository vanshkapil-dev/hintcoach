// The same shapes as the Java DTOs in backend/src/main/java/dev/hintcoach/dto.

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
export type Language = 'JAVA' | 'CPP' | 'PYTHON' | 'JAVASCRIPT';

export interface Problem {
  slug: string;
  title: string;
  difficulty: Difficulty;
  description: string;
  constraints: string;
  examples: string;
}

export interface Session {
  token: string;
  expiresAt: string;
  email: string;
}

export interface Quota {
  hintsRemaining: number;
  hintsLimit: number;
  codeChecksRemaining: number;
  codeChecksLimit: number;
  resetsAt: string;
}

export interface Hint {
  level: number;
  content: string;
}

export interface OpenedProblem {
  slug: string;
  title: string;
  difficulty: Difficulty;
  pattern: string | null;
  hints: Hint[];
}

export interface HintResult extends Hint {
  pattern: string | null;
  quota: Quota;
}

export interface CodeCheckResult {
  timeComplexity: string;
  spaceComplexity: string;
  bugs: string[];
  edgeCases: string[];
  suggestions: string[];
  quota: Quota;
}

export interface Progress {
  problemsAttempted: number;
  hintsRequested: number;
  codeChecks: number;
  hintsByLevel: { level: number; count: number }[];
  patterns: { pattern: string; hints: number; problems: number }[];
  dailyActivity: { date: string; hints: number; codeChecks: number }[];
}
