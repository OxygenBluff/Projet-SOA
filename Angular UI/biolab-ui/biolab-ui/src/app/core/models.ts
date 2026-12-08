export type Permission = 'READ' | 'WRITE' | 'EXPORT';

export interface AuthResponse { accessToken: string; refreshToken: string; }

/** What we read from the access token, for display only. The servers verify the signature, not us. */
export interface UserInfo { id: string; roles: string[]; clearance: number; sid: string; exp: number; }

export interface ExperimentSummary { id: string; title: string; }
export interface Experiment { id: string; title: string; description: string; status: string; createdBy: string; createdAt: string; }
export interface LabResult { id: string; value: string | number; unit: string; recordedAt: string; }
export interface Observation { id: string; text: string; author: string; createdAt: string; }

/** A ticket held in memory. expiresAt is a timestamp in milliseconds. */
export interface Ticket { id: string; resourceId: string; permissions: Permission[]; expiresAt: number; }
export interface IssueResult { granted: boolean; reason?: string; }

/** Lists may come back plain or wrapped in a page object. */
export type Page<T> = { content: T[] };
