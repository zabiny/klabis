-- Database Cleanup Script for Testing
-- Deletes all data from application tables in correct order to prevent FK violations
-- Use this in tests to ensure clean state between test runs

-- Disable foreign key checks for faster cleanup (optional)
-- SET FOREIGN_KEY_CHECKS = 0;  -- MySQL
-- SET REFERENTIAL_INTEGRITY FALSE;  -- H2

-- OAuth2 authorization consent (must be before oauth2_registered_client)
DELETE FROM oauth2_authorization_consent;

-- OAuth2 authorization records (references oauth2_registered_client)
DELETE FROM oauth2_authorization;

-- OAuth2 registered clients
DELETE FROM oauth2_registered_client;

-- Notification devices (owned by notifications module, FK → common.users with cascade)
DELETE FROM notifications.notification_device;

-- Calendar feed tokens (owned by calendar module, FK → common.users with cascade)
DELETE FROM calendar.calendar_feed_token;

-- Users aggregate (password tokens and user permissions are deleted through cascade)
-- DELETE FROM common.password_setup_tokens;
-- DELETE FROM common.user_permissions;
DELETE FROM common.users;

-- Event publication outbox table
DELETE FROM event_publication;

-- Calendar items (references events)
DELETE FROM calendar.calendar_items;

-- Events table (registrations are deleted through cascade)
-- DELETE FROM events.event_registrations;
DELETE FROM events.events;

-- Event types (must follow events due to FK: events.events.event_type_id → events.event_types.id)
DELETE FROM events.event_types;

-- User groups — unified table covering FREE (FreeGroup), TRAINING, FAMILY aggregate types
-- Child tables cascade on user_groups delete, but explicit deletes preserve order clarity
DELETE FROM groups.user_group_invitations;
DELETE FROM groups.user_group_members;
DELETE FROM groups.user_group_owners;
DELETE FROM groups.user_groups;

-- Tags (attachments are deleted through cascade)
DELETE FROM common.tags;

-- Finance transactions (must precede member_account due to FK constraint)
DELETE FROM finance.finance_transaction;

-- Member financial accounts (owned by finance module, no FK to members table by design)
DELETE FROM finance.member_account;

-- Sync engine (attempt history and schedule both reference sync_record, so they go first;
-- sync_schedule since proposal.md task 2.3/4.7 — every enrolled record gets one)
DELETE FROM sync.sync_attempt;
DELETE FROM sync.sync_schedule;
DELETE FROM sync.sync_record;

-- Membership fees (fee group memberships → groups → levels, rules, publications)
DELETE FROM membershipfees.membership_fee_group_members;
DELETE FROM membershipfees.membership_fee_group_rule_snapshot;
DELETE FROM membershipfees.membership_fee_group;
DELETE FROM membershipfees.fee_selection_campaign_level;
DELETE FROM membershipfees.fee_selection_campaign;
DELETE FROM membershipfees.yearly_fee_charge_marker;
DELETE FROM membershipfees.membership_payment_rule;
DELETE FROM membershipfees.membership_fee_type;

-- Members table
DELETE FROM members.members;
DELETE FROM members.legal_guardians;

-- Re-enable foreign key checks (if disabled above)
-- SET FOREIGN_KEY_CHECKS = 1;  -- MySQL
-- SET REFERENTIAL_INTEGRITY TRUE;  -- H2
