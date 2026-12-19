export type ContributionKind = 'transliteration' | 'dictionary' | 'sentence';
export type ContributionStatus = 'pending' | 'verified' | 'rejected' | 'disputed';
export type SentenceTag =
	| 'standard'
	| 'colloquial'
	| 'mixed-nepali-english'
	| 'regional'
	| 'literary';
export type VoteType = 'verify' | 'reject' | 'correction';
export type AbuseReason = 'spam' | 'pii' | 'abusive' | 'wrong_language' | 'copyright' | 'other';
export type AdminModerationAction = 'verify' | 'reject' | 'dispute' | 'restore_pending';

export interface ContributionRecord {
	id: string;
	kind: ContributionKind;
	status: ContributionStatus;
	romanizedInput: string | null;
	devanagariText: string;
	alternativeSpellings: string[];
	meaningPos: string | null;
	usageExample: string | null;
	sentenceTag: SentenceTag | null;
	contextNote: string | null;
	contributorHandle: string | null;
	isAnonymous: boolean;
	cc0Consent: boolean;
	contentHash: string;
	confirmCount: number;
	rejectCount: number;
	reportCount: number;
	moderatorNote: string | null;
	createdAt: string;
	updatedAt: string;
	verifiedAt: string | null;
}

export interface ContributionVoteRecord {
	id: string;
	contributionId: string;
	voterFingerprint: string;
	voteType: VoteType;
	suggestedCorrection: string | null;
	comment: string | null;
	createdAt: string;
}

export interface AbuseReportRecord {
	id: string;
	contributionId: string;
	reporterFingerprint: string;
	reason: AbuseReason;
	details: string | null;
	resolved: boolean;
	createdAt: string;
}

export interface ModerationEventRecord {
	id: string;
	contributionId: string;
	actor: string;
	action: string;
	previousStatus: ContributionStatus | null;
	newStatus: ContributionStatus;
	reason: string | null;
	createdAt: string;
}

export interface ContributionCreateInput {
	kind: ContributionKind;
	romanizedInput?: string | null;
	devanagariText: string;
	alternativeSpellings?: string[] | string;
	meaningPos?: string | null;
	usageExample?: string | null;
	sentenceTag?: SentenceTag | null;
	contextNote?: string | null;
	contributorHandle?: string | null;
	isAnonymous?: boolean;
	cc0Consent: boolean;
}

export interface ContributionFilter {
	status?: ContributionStatus | 'all';
	kind?: ContributionKind | 'all';
	search?: string;
	limit?: number;
	offset?: number;
}

export interface LeaderboardEntry {
	handle: string;
	verifiedCount: number;
	transliterationCount: number;
	dictionaryCount: number;
	sentenceCount: number;
}

export interface LabStats {
	storageMode: 'postgres' | 'memory';
	total: number;
	pending: number;
	verified: number;
	rejected: number;
	disputed: number;
	openAbuseReports: number;
	byKind: Record<ContributionKind, number>;
	leaderboard: LeaderboardEntry[];
}
