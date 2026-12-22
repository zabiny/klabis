import type {components} from "./klabisApi.d.ts";

export * from './types';
export * from './halTypes';

export type Link = components["schemas"]["Link"];

// Re-export specific password setup types from schemas
export type SetPasswordRequest = components["schemas"]["SetPasswordRequest"];
export type PasswordSetupResponse = components["schemas"]["PasswordSetupResponse"];
export type TokenRequestRequest = components["schemas"]["TokenRequestRequest"];
export type TokenRequestResponse = components["schemas"]["TokenRequestResponse"];
export type ValidateTokenResponse = components["schemas"]["ValidateTokenResponse"];
