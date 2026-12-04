export type ErrorCode =
  | 'VALIDATION_ERROR'
  | 'BAD_REQUEST'
  | 'UNAUTHORIZED'
  | 'INVALID_CREDENTIALS'
  | 'FORBIDDEN'
  | 'NOT_FOUND'
  | 'EMAIL_TAKEN'
  | 'QUEST_EXPIRED'
  | 'QUEST_UNAVAILABLE'
  | 'SESSION_ABANDONED'
  | 'CHALLENGE_ENDED'
  | 'CHALLENGE_UNAVAILABLE'
  | 'PLACES_DISABLED'
  | 'PLACES_MISCONFIGURED'
  | 'PLACES_UPSTREAM_ERROR'
  | 'PLACES_BUSY'
  | 'PLACES_TIMEOUT'
  | 'PLACES_AREA_REQUIRED'
  | 'PLACES_AREA_TOO_LARGE'
  | 'CONFLICT'
  | 'PAYLOAD_TOO_LARGE'
  | 'UNSUPPORTED_MEDIA_TYPE'
  | 'RATE_LIMITED'
  | 'SERVICE_UNAVAILABLE'
  | 'INTERNAL';

export interface ErrorDetail {
  field?: string;
  message: string;
}

/** An expected, client-facing failure. Anything else becomes a generic 500. */
export class AppError extends Error {
  constructor(
    public readonly statusCode: number,
    public readonly code: ErrorCode,
    message: string,
    public readonly details?: ErrorDetail[],
    /** Extra response headers (e.g. Retry-After). */
    public readonly headers?: Record<string, string>,
  ) {
    super(message);
    this.name = 'AppError';
  }
}

export const Errors = {
  validation: (message: string, details?: ErrorDetail[]) => new AppError(400, 'VALIDATION_ERROR', message, details),
  unauthorized: (message = 'Authentication required.') => new AppError(401, 'UNAUTHORIZED', message),
  invalidCredentials: () => new AppError(401, 'INVALID_CREDENTIALS', 'Email or password is incorrect.'),
  notFound: (what = 'Resource') => new AppError(404, 'NOT_FOUND', `${what} not found.`),
  emailTaken: () => new AppError(409, 'EMAIL_TAKEN', 'An account with this email already exists.'),
  questExpired: () => new AppError(409, 'QUEST_EXPIRED', 'This quest expired before it was checked in.'),
  questUnavailable: () => new AppError(409, 'QUEST_UNAVAILABLE', 'This quest is no longer available.'),
  sessionAbandoned: () =>
    new AppError(409, 'SESSION_ABANDONED', 'This session ran for more than 12 hours without being stopped, so it was closed without counting any time.'),
  challengeEnded: () => new AppError(409, 'CHALLENGE_ENDED', 'This challenge has already ended.'),
  challengeUnavailable: () => new AppError(409, 'CHALLENGE_UNAVAILABLE', 'This challenge is no longer available.'),
  placesDisabled: () =>
    new AppError(503, 'PLACES_DISABLED', 'Nearby place search is not set up on this server.'),
  placesMisconfigured: () =>
    new AppError(503, 'PLACES_MISCONFIGURED', "Nearby place search isn't available right now because this server's places setup needs attention."),
  placesUpstream: () =>
    new AppError(502, 'PLACES_UPSTREAM_ERROR', "The places service didn't respond. Please try again."),
  placesBusy: (retryAfterSeconds: number) =>
    new AppError(503, 'PLACES_BUSY', 'The map data service is busy right now. Please try again in a few minutes.', undefined, {
      'retry-after': String(Math.max(1, Math.ceil(retryAfterSeconds))),
    }),
  placesTimeout: () =>
    new AppError(504, 'PLACES_TIMEOUT', 'The map data service took too long to answer. Try a smaller area or try again later.'),
  placesAreaRequired: () =>
    new AppError(400, 'PLACES_AREA_REQUIRED', 'Choose an area on the map (or use your location) before searching by name.'),
  placesAreaTooLarge: () =>
    new AppError(400, 'PLACES_AREA_TOO_LARGE', 'That area is too large to search. Zoom in and try again.'),
};

export interface ErrorEnvelope {
  error: { code: ErrorCode; message: string; details?: ErrorDetail[] };
  requestId: string;
}
