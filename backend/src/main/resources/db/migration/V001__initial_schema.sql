-- Initial schema for Klabis backend
-- Created: 2026-02-09
-- Squashed from historical V001-V013 migrations
--
-- This single migration creates the complete database schema for a fresh database.
-- Bootstrap data (admin user, OAuth2 clients) managed by BootstrapDataLoader component
--
-- Domain tables are organized into module schemas:
--   members, common, events, calendar, groups, finance, membershipfees, sync, notifications
-- Framework tables (Spring AS, Spring Modulith) remain in public schema.
--
-- Tables in dependency order:
-- 1. members.members (no dependencies)
-- 2. common.users (no dependencies)
-- 3. common.user_permissions (FK → common.users)
-- 4. common.password_setup_tokens (FK → common.users)
-- 4a. events.disciplines (no dependencies — local ORIS-sourced discipline catalog)
-- 4b. events.event_types (no dependencies — must precede events)
-- 5. events.events (FK → members.members, events.event_types)
-- 6. events.event_registrations (FK → events.events, members.members)
-- 7. calendar.calendar_items (FK → events.events)
-- 8. members.birth_number_audit_log (no FK)
-- 9. groups.user_groups (unified table: type discriminator FREE/TRAINING/LEGAL_GUARDIAN)
-- 10. groups.user_group_owners + user_group_members + user_group_invitations (FK → groups.user_groups)
-- 37. sync.sync_record (no FK — opaque entity/external references)
-- 38. sync.sync_attempt (FK → sync.sync_record)
--
-- OAuth2 infrastructure tables created in V002 migration
-- Spring Modulith infrastructure tables created in V003 migration

-- ============================================================================
-- MODULE SCHEMAS
-- ============================================================================

CREATE SCHEMA members;
CREATE SCHEMA common;
CREATE SCHEMA events;
CREATE SCHEMA calendar;
CREATE SCHEMA groups;
CREATE SCHEMA finance;
CREATE SCHEMA membershipfees;
CREATE SCHEMA sync;
CREATE SCHEMA notifications;

-- ============================================================================
-- 1. MEMBERS TABLE
-- Stores member registration and personal information
-- ============================================================================

CREATE TABLE members.members
(
    id                    UUID PRIMARY KEY,
    registration_number   VARCHAR(7)   NOT NULL UNIQUE,

    -- Personal information
    first_name            VARCHAR(100) NOT NULL,
    last_name             VARCHAR(100) NOT NULL,
    date_of_birth         DATE         NOT NULL,
    nationality           VARCHAR(3)   NOT NULL,
    gender                VARCHAR(10)  NOT NULL,

    -- Contact information
    email                 VARCHAR(255), -- Member's primary email address (validated at application layer)
    phone                 VARCHAR(50),  -- Member's primary phone number (validated at application layer)

    -- Address information
    street                VARCHAR(200), -- Street address
    city                  VARCHAR(100), -- City name
    postal_code           VARCHAR(20),  -- Postal or ZIP code
    country               VARCHAR(2),   -- Country code (ISO 3166-1 alpha-2 format, e.g., 'CZ', 'US')

    -- Status
    is_active             BOOLEAN      NOT NULL DEFAULT TRUE,

    -- Derived completeness (see MemberCompleteness): materialised as of the last save for the member list
    -- filter; the member detail computes it live (design.md D7 of legal-guardians-via-groups)
    data_incomplete       BOOLEAN      NOT NULL DEFAULT FALSE,

    -- Member self-edit fields (from V009)
    chip_number           VARCHAR(50),
    identity_card_number  VARCHAR(50),
    identity_card_validity_date DATE,
    medical_course_completion_date DATE,
    medical_course_validity_date DATE,
    trainer_license_level VARCHAR(10),
    trainer_license_validity_date DATE,
    referee_license_level VARCHAR(10),
    referee_license_validity_date DATE,
    driving_license_group VARCHAR(10),
    dietary_restrictions  VARCHAR(500),

    -- Birth number and bank account (GDPR sensitive fields)
    birth_number          VARCHAR(255),
    bank_account_number   VARCHAR(50),

    -- Suspension fields
    suspension_reason     VARCHAR(20),
    suspended_at          TIMESTAMP,
    suspension_note       VARCHAR(500),
    suspended_by          VARCHAR(100),

    -- Audit fields
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by            VARCHAR(100) NOT NULL,
    modified_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by           VARCHAR(100) NOT NULL,
    version               BIGINT       NOT NULL DEFAULT 0
);

-- Indexes for members
CREATE INDEX idx_members_registration_number ON members.members (registration_number);
CREATE INDEX idx_members_last_name ON members.members (last_name);
CREATE INDEX idx_members_date_of_birth ON members.members (date_of_birth);
CREATE INDEX idx_members_is_active ON members.members (is_active);

-- Comments for members table
COMMENT ON TABLE members.members IS 'Stores club member registration and personal information';
COMMENT ON COLUMN members.members.registration_number IS 'Unique registration number in format XXXYYDD (club code + birth year + sequence)';
COMMENT ON COLUMN members.members.email IS 'Member primary email address (validated at application layer)';
COMMENT ON COLUMN members.members.phone IS 'Member primary phone number (validated at application layer)';
COMMENT ON COLUMN members.members.street IS 'Street address (nullable)';
COMMENT ON COLUMN members.members.city IS 'City name (nullable)';
COMMENT ON COLUMN members.members.postal_code IS 'Postal or ZIP code (nullable)';
COMMENT ON COLUMN members.members.country IS 'Country code using ISO 3166-1 alpha-2 format (nullable, e.g., CZ, US, SK)';
COMMENT ON COLUMN members.members.is_active IS 'Soft delete flag - false means member is deactivated';
COMMENT ON COLUMN members.members.chip_number IS 'Member identification chip number (nullable, max 50 characters)';
COMMENT ON COLUMN members.members.identity_card_number IS 'Identity card number (nullable, max 50 characters)';
COMMENT ON COLUMN members.members.identity_card_validity_date IS 'Identity card validity expiration date (nullable)';
COMMENT ON COLUMN members.members.medical_course_completion_date IS 'Medical course completion date (nullable)';
COMMENT ON COLUMN members.members.medical_course_validity_date IS 'Medical course validity expiration date (nullable)';
COMMENT ON COLUMN members.members.trainer_license_level IS 'Trainer license level (nullable, enum T1/T2/T3)';
COMMENT ON COLUMN members.members.trainer_license_validity_date IS 'Trainer license validity expiration date (nullable)';
COMMENT ON COLUMN members.members.referee_license_level IS 'Referee license level (nullable, enum R1/R2/R3)';
COMMENT ON COLUMN members.members.referee_license_validity_date IS 'Referee license validity expiration date (nullable)';
COMMENT ON COLUMN members.members.driving_license_group IS 'Driving license group/category (nullable, max 10 characters, e.g., BE, C1, C1E)';
COMMENT ON COLUMN members.members.dietary_restrictions IS 'Dietary restrictions or food allergies (nullable, max 500 characters)';
COMMENT ON COLUMN members.members.birth_number IS 'Czech birth number (rodné číslo), encrypted with AES-256-GCM, format RRMMDD/XXXX (nullable, only for Czech nationals)';
COMMENT ON COLUMN members.members.bank_account_number IS 'Bank account number in IBAN or domestic Czech format for expense reimbursement (nullable)';

-- ============================================================================
-- 2. USERS TABLE
-- User accounts for authentication
-- ============================================================================

CREATE TABLE common.users
(
    id                      UUID PRIMARY KEY,
    user_name               VARCHAR(7)   NOT NULL UNIQUE,
    alt_user_name           VARCHAR(7)   UNIQUE,
    password_hash           VARCHAR(255) NOT NULL,
    account_status          VARCHAR(50)  NOT NULL DEFAULT 'ACTIVE',

    -- Audit fields (from V008)
    created_at              TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    modified_at             TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    version                 BIGINT       DEFAULT 0,

    -- Audit creator fields (from V011)
    created_by              VARCHAR(100),
    last_modified_by        VARCHAR(100)
);

-- Indexes for users
CREATE INDEX idx_users_user_name ON common.users (user_name);
CREATE INDEX idx_users_account_status ON common.users (account_status);
CREATE INDEX idx_users_created_at ON common.users (created_at);

-- Comments for users table
COMMENT ON TABLE common.users IS 'User accounts for authentication';
COMMENT ON COLUMN common.users.user_name IS 'Unique username for login. For members, auto-populated from registration number (XXXYYDD format). For standalone users, can be any unique string.';
COMMENT ON COLUMN common.users.alt_user_name IS 'Optional second login accepted at login and activation. Former EXT login number of a taken-over legal guardian.';
COMMENT ON COLUMN common.users.password_hash IS 'BCrypt-hashed password';

-- ============================================================================
-- 3. USER_PERMISSIONS TABLE
-- User permissions/authorities, separated from User entity for authorization
-- Note: user_authorities table (V002) was deprecated and removed - authorization uses this table exclusively
-- ============================================================================

CREATE TABLE common.user_permissions
(
    user_id          UUID PRIMARY KEY REFERENCES common.users (id) ON DELETE CASCADE,
    authorities      VARCHAR(1000) NOT NULL, -- JSON array of authority strings: ["MEMBERS:READ", "TRAINING:VIEW"]
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       VARCHAR(100),           -- User who created these permissions
    modified_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_modified_by VARCHAR(100),           -- User who last modified these permissions
    version          BIGINT        NOT NULL DEFAULT 0  -- Optimistic locking
);

-- Index for user_permissions
CREATE INDEX idx_user_permissions_user_id ON common.user_permissions (user_id);

-- Comments for user_permissions
COMMENT ON TABLE common.user_permissions IS 'User permissions/authorities, separated from User entity for authorization';
COMMENT ON COLUMN common.user_permissions.user_id IS 'Reference to user (UUID)';
COMMENT ON COLUMN common.user_permissions.authorities IS 'Direct authorities as JSON array string (e.g., ["MEMBERS:READ", "TRAINING:VIEW"])';
COMMENT ON COLUMN common.user_permissions.created_at IS 'Timestamp when permissions were created';
COMMENT ON COLUMN common.user_permissions.created_by IS 'User who created these permissions';
COMMENT ON COLUMN common.user_permissions.modified_at IS 'Timestamp when permissions were last modified';
COMMENT ON COLUMN common.user_permissions.last_modified_by IS 'User who last modified these permissions';

-- ============================================================================
-- 4. PASSWORD_SETUP_TOKENS TABLE
-- Tokens for user self-service password setup during account activation
-- ============================================================================

CREATE TABLE common.password_setup_tokens
(
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES common.users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP   NOT NULL,
    used_at    TIMESTAMP,
    used_by_ip VARCHAR(45),
    created_by  VARCHAR(100),
    modified_at TIMESTAMP,
    modified_by VARCHAR(100),
    version     BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT unique_user_token UNIQUE (user_id, created_at)
);

-- Indexes for password_setup_tokens
CREATE INDEX idx_password_tokens_user_id ON common.password_setup_tokens (user_id);
CREATE INDEX idx_password_tokens_token_hash ON common.password_setup_tokens (token_hash);
CREATE INDEX idx_password_tokens_expires_at ON common.password_setup_tokens (expires_at);
CREATE INDEX idx_password_tokens_created_at ON common.password_setup_tokens (created_at);

-- Comments for password_setup_tokens
COMMENT ON TABLE common.password_setup_tokens IS 'Tokens for user self-service password setup during account activation';
COMMENT ON COLUMN common.password_setup_tokens.id IS 'Unique token identifier (UUID)';
COMMENT ON COLUMN common.password_setup_tokens.user_id IS 'Reference to user account requiring password setup';
COMMENT ON COLUMN common.password_setup_tokens.token_hash IS 'SHA-256 hash of the random token (never store plain text)';
COMMENT ON COLUMN common.password_setup_tokens.created_at IS 'Token generation timestamp';
COMMENT ON COLUMN common.password_setup_tokens.expires_at IS 'Token expiration timestamp (typically 4 hours after generation)';
COMMENT ON COLUMN common.password_setup_tokens.used_at IS 'Timestamp when token was used to set password (null if unused)';
COMMENT ON COLUMN common.password_setup_tokens.used_by_ip IS 'IP address of user who set password (for security audit)';
COMMENT ON COLUMN common.password_setup_tokens.created_by IS 'Identifier of who created this token (for audit trail)';
COMMENT ON COLUMN common.password_setup_tokens.modified_at IS 'Timestamp when token was last modified';
COMMENT ON COLUMN common.password_setup_tokens.modified_by IS 'Identifier of who last modified this token (for audit trail)';
COMMENT ON COLUMN common.password_setup_tokens.version IS 'Optimistic locking version for concurrent modification detection';

-- ============================================================================
-- 4aa. TAGS and TAG_ATTACHMENTS TABLES
-- Generic tagging component: tags (defined by a source, e.g. a training group) and
-- their attachments to taggable objects (events, calendar items) owned by other modules.
-- ============================================================================

CREATE TABLE common.tags
(
    id           UUID         NOT NULL PRIMARY KEY,
    name         VARCHAR(200) NOT NULL,
    source_kind  VARCHAR(50)  NOT NULL,
    source_id    UUID         NOT NULL,
    object_types VARCHAR(100) NOT NULL,

    -- Audit fields
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   VARCHAR(100) NOT NULL,
    modified_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by  VARCHAR(100) NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT uq_tags_source UNIQUE (source_kind, source_id)
);

CREATE INDEX idx_tags_name ON common.tags (name);

CREATE TABLE common.tag_attachments
(
    tag_id      UUID        NOT NULL REFERENCES common.tags (id) ON DELETE CASCADE,
    object_type VARCHAR(30) NOT NULL,
    object_id   UUID        NOT NULL,

    PRIMARY KEY (tag_id, object_type, object_id)
);

CREATE INDEX idx_tag_attachments_object ON common.tag_attachments (object_type, object_id);

COMMENT ON TABLE common.tags IS 'Tags attachable to objects of the listed types; each defined by a source (at most one tag per source)';
COMMENT ON COLUMN common.tags.source_kind IS 'Kind of the source that defined the tag, e.g. TRAINING_GROUP';
COMMENT ON COLUMN common.tags.source_id IS 'Id of the source object (no foreign key; the source module keeps the tag in step)';
COMMENT ON COLUMN common.tags.object_types IS 'Comma-separated TaggableType values the tag may be attached to';
COMMENT ON TABLE common.tag_attachments IS 'Attachments of tags to taggable objects; no foreign key to the tagged objects, owners detach on delete';

-- ============================================================================
-- 4a. DISCIPLINES TABLE
-- Local, ORIS-sourced catalog of orienteering disciplines that event types can
-- be mapped to. Per ADR-005, carries no orisId column — the ORIS correlation
-- is tracked exclusively by the synchronisation engine's own sync.sync_record.
-- ============================================================================

CREATE TABLE events.disciplines
(
    id          UUID         NOT NULL PRIMARY KEY,
    code        VARCHAR(50)  NOT NULL,
    name        VARCHAR(200) NOT NULL,
    archived    BOOLEAN      NOT NULL DEFAULT FALSE,

    -- Audit fields
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    modified_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0
);

-- Comments for disciplines
COMMENT ON TABLE events.disciplines IS 'Local, ORIS-sourced catalog of orienteering disciplines that event types can be mapped to';
COMMENT ON COLUMN events.disciplines.code IS 'Short discipline code (e.g. OB)';
COMMENT ON COLUMN events.disciplines.name IS 'Display name of the discipline (e.g. Orientační běh)';
COMMENT ON COLUMN events.disciplines.archived IS 'Soft-delete flag — archived disciplines are hidden from new assignments but existing EventType references keep working';

-- ============================================================================
-- 4b. EVENT_TYPES TABLE
-- Catalog of event types (e.g. Training, Race, Championship) managed by admin
-- Must be created before events table due to FK dependency
-- ============================================================================

CREATE TABLE events.event_types
(
    id          UUID         NOT NULL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    color       VARCHAR(7)   NULL,
    sort_order  INT          NOT NULL,

    -- Audit fields
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    modified_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0
);

-- Indexes for event_types
-- Case-insensitive uniqueness is enforced at application layer (existsByNameIgnoreCase).
-- A functional index CREATE UNIQUE INDEX ON event_types (LOWER(name)) is the correct
-- PostgreSQL constraint, but H2 2.x does not support functional indexes — rejected by the
-- test suite. The plain index below enforces exact-case uniqueness at the DB level only;
-- the application-layer check covers the case-insensitive invariant.
CREATE UNIQUE INDEX idx_event_types_name ON events.event_types (name);
CREATE INDEX idx_event_types_sort_order ON events.event_types (sort_order);

-- Comments for event_types
COMMENT ON TABLE events.event_types IS 'Catalog of event types managed by admin (e.g. Training, Race, Championship)';
COMMENT ON COLUMN events.event_types.name IS 'Display name of the event type — unique case-insensitively';
COMMENT ON COLUMN events.event_types.color IS 'Optional hex color code for display (e.g. #ff0000)';
COMMENT ON COLUMN events.event_types.sort_order IS 'Position in sorted lists and filters; newly created types get MAX+1';

-- ============================================================================
-- 4c. EVENT_TYPE_DISCIPLINES TABLE
-- Maps local disciplines (events.disciplines) to event types (each discipline belongs to
-- at most one event type).
-- ============================================================================

CREATE TABLE events.event_type_disciplines
(
    event_type_id UUID NOT NULL REFERENCES events.event_types (id) ON DELETE CASCADE,
    discipline_id UUID NOT NULL REFERENCES events.disciplines (id)
);

CREATE UNIQUE INDEX idx_event_type_disciplines_discipline ON events.event_type_disciplines (discipline_id);

-- ============================================================================
-- 5. EVENTS TABLE
-- Stores orienteering event information
-- ============================================================================

CREATE TABLE events.events
(
    id                   UUID PRIMARY KEY,
    name                 VARCHAR(200) NOT NULL,
    event_date           DATE         NOT NULL,
    location             VARCHAR(200) NULL,
    member_info          VARCHAR(2000) NULL,
    organizer            VARCHAR(10)  NOT NULL,
    website_url          VARCHAR(500) NULL,
    status               VARCHAR(20)  NOT NULL,

    -- Registration deadlines: up to 3 sequential deadlines (d2 requires d1, d3 requires d2; all non-decreasing)
    registration_deadline  DATE         NULL,
    registration_deadline_2 DATE        NULL,
    registration_deadline_3 DATE        NULL,

    -- Optional free-text reason provided when the event is cancelled (null when not cancelled or no reason given)
    cancellation_reason  VARCHAR(500)  NULL,

    -- Optional event type reference from the event-types catalog
    event_type_id        UUID         NULL REFERENCES events.event_types(id),

    -- Event ranking/level from ORIS (null for events without a defined competition level)
    level_id             INT          NULL,
    level_short_name     VARCHAR(20)  NULL,
    level_name           VARCHAR(100) NULL,

    -- Base entry fee (null for events without a defined entry fee)
    base_entry_fee_amount   DECIMAL(10, 2) NULL,
    base_entry_fee_currency CHAR(3)        NULL,

    -- Opt-in shared-service offers (off by default; editable while the event is DRAFT or ACTIVE)
    transport_mode               VARCHAR(20) NOT NULL DEFAULT 'NONE',
    bus_capacity                 INT NULL CHECK (bus_capacity >= 1),
    bus_substitutes              INT NULL CHECK (bus_substitutes >= 0),
    shared_accommodation_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    accommodation_capacity       INT NULL CHECK (accommodation_capacity >= 1),
    accommodation_substitutes    INT NULL CHECK (accommodation_substitutes >= 0),

    -- SI card policy: how the event uses SI cards and whether the organiser rents them out
    si_usage                     VARCHAR(20) NOT NULL DEFAULT 'REQUIRED',
    si_rental_allowed            BOOLEAN NOT NULL DEFAULT TRUE,

    -- Audit fields
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by           VARCHAR(100) NOT NULL,
    modified_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by          VARCHAR(100) NOT NULL,
    version              BIGINT       NOT NULL DEFAULT 0
);

-- Indexes for events
CREATE INDEX idx_events_status ON events.events (status);
CREATE INDEX idx_events_event_date ON events.events (event_date);
CREATE INDEX idx_events_organizer ON events.events (organizer);

-- Comments for events
COMMENT ON TABLE events.events IS 'Stores orienteering event information';
COMMENT ON COLUMN events.events.id IS 'Unique event identifier (UUID)';
COMMENT ON COLUMN events.events.name IS 'Name of the event';
COMMENT ON COLUMN events.events.event_date IS 'Date when the event takes place';
COMMENT ON COLUMN events.events.location IS 'Location description (city, venue, etc.) — nullable, not all events have a known location';
COMMENT ON COLUMN events.events.member_info IS 'Practical information for club members (meeting time and place, what to bring) — Klabis-owned, never synchronised from ORIS; blank is stored as NULL';
COMMENT ON COLUMN events.events.organizer IS 'Organizer code (e.g., OOB for OOB Zdar nad Sazavou)';
COMMENT ON COLUMN events.events.website_url IS 'Optional URL to event website or ORIS';
COMMENT ON COLUMN events.events.registration_deadline IS 'First (earliest) registration deadline; null means no deadlines configured';
COMMENT ON COLUMN events.events.registration_deadline_2 IS 'Second registration deadline; requires registration_deadline to be set';
COMMENT ON COLUMN events.events.registration_deadline_3 IS 'Third (latest) registration deadline; requires registration_deadline_2 to be set';
COMMENT ON COLUMN events.events.status IS 'Event status (e.g., DRAFT, PUBLISHED, CANCELLED, COMPLETED)';
COMMENT ON COLUMN events.events.transport_mode IS 'How the event offers transport (NONE, CLUB_BUS, CARPOOL, COMBINED); NONE by default';
COMMENT ON COLUMN events.events.bus_capacity IS 'Number of club bus seats; null means unlimited. Kept when the transport mode has no bus';
COMMENT ON COLUMN events.events.bus_substitutes IS 'Number of club bus substitutes (0 = none); null means unlimited substitutes and is the only value stored when bus_capacity is null';
COMMENT ON COLUMN events.events.shared_accommodation_enabled IS 'Whether the event offers shared accommodation for members to opt into; off by default';
COMMENT ON COLUMN events.events.accommodation_capacity IS 'Number of shared accommodation beds; null means unlimited. Kept when the accommodation offer is off';
COMMENT ON COLUMN events.events.accommodation_substitutes IS 'Number of accommodation substitutes (0 = none); null means unlimited substitutes and is the only value stored when accommodation_capacity is null';
COMMENT ON COLUMN events.events.si_usage IS 'How the event uses SI cards: NOT_USED, OPTIONAL or REQUIRED';
COMMENT ON COLUMN events.events.si_rental_allowed IS 'Whether participants may rent an SI card from the organiser; always false when si_usage is NOT_USED';
COMMENT ON COLUMN events.events.created_at IS 'Timestamp when event was created';
COMMENT ON COLUMN events.events.created_by IS 'User who created the event';
COMMENT ON COLUMN events.events.modified_at IS 'Timestamp when event was last modified';
COMMENT ON COLUMN events.events.modified_by IS 'User who last modified the event';
COMMENT ON COLUMN events.events.version IS 'Optimistic locking version';

-- ============================================================================
-- 6d. EVENT_CARS TABLE
-- Private cars offered for an event. A car belongs to the event, not to a registration; the driver is any user
-- (a member or a non-member legal guardian), at most one car per driver and event.
-- ============================================================================

CREATE TABLE events.event_cars
(
    id             UUID PRIMARY KEY,
    event_id       UUID         NOT NULL REFERENCES events.events (id) ON DELETE CASCADE,
    -- No foreign key: users and members share one id and the events module does not own the users table
    driver_user_id UUID         NOT NULL,
    seats          INT          NOT NULL CHECK (seats >= 1),
    note           VARCHAR(255) NULL,

    CONSTRAINT uk_event_cars_event_driver UNIQUE (event_id, driver_user_id)
);

CREATE INDEX idx_event_cars_event_id ON events.event_cars (event_id);

COMMENT ON TABLE events.event_cars IS 'Private cars offered for an event';
COMMENT ON COLUMN events.event_cars.id IS 'Car identifier (UUID)';
COMMENT ON COLUMN events.event_cars.event_id IS 'Reference to the event';
COMMENT ON COLUMN events.event_cars.driver_user_id IS 'The user who drives the car (member or non-member legal guardian)';
COMMENT ON COLUMN events.event_cars.seats IS 'Seats offered, the driver not included';
COMMENT ON COLUMN events.event_cars.note IS 'Optional remark of the driver, e.g. departure time and place';

-- ============================================================================
-- 7. EVENT_REGISTRATIONS TABLE
-- Stores member registrations for events
-- ============================================================================

CREATE TABLE events.event_registrations
(
    id             UUID PRIMARY KEY,
    event_id       UUID       NOT NULL REFERENCES events.events (id) ON DELETE CASCADE,
    member_id      UUID       NOT NULL REFERENCES members.members (id) ON DELETE CASCADE,
    si_card_number VARCHAR(8) NULL,
    category_id    UUID NULL,
    registered_at  TIMESTAMP  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Member's opt-in choices for the event's shared-service offers (off by default; only meaningful
    -- while the matching offer is enabled on the event, retained but ignored when it is turned off)
    transport_requested_at     TIMESTAMP,
    -- Domain id of the car (events.event_cars.id) the member is seated in as a passenger; only meaningful together
    -- with transport_requested_at. No foreign key: both rows belong to one aggregate that is rewritten as a whole
    transport_car_id           UUID NULL,
    accommodation_requested_at TIMESTAMP,

    -- Member asked to borrow an SI card from the organiser; may stand in for a missing si_card_number
    wants_to_rent_si BOOLEAN NOT NULL DEFAULT FALSE,

    internal_note  VARCHAR(255) NULL,
    oris_note      VARCHAR(255) NULL,

    -- The ORIS entry this registration was matched with has disappeared; the registration is kept
    missing_in_oris BOOLEAN NOT NULL DEFAULT FALSE,

    -- Excuse recorded after the registration deadline; the member stays registered
    excuse_reason VARCHAR(500) NULL,
    excused_at    TIMESTAMP NULL,

    -- Checked in the event's roll-call; never set together with an excuse
    present BOOLEAN NOT NULL DEFAULT FALSE,

    -- Unique constraint: one registration per member per event
    CONSTRAINT uk_event_registrations_event_member UNIQUE (event_id, member_id)
);

-- Indexes for event_registrations
CREATE INDEX idx_event_registrations_event_id ON events.event_registrations (event_id);

-- Comments for event_registrations
COMMENT ON TABLE events.event_registrations IS 'Stores member registrations for events';
COMMENT ON COLUMN events.event_registrations.id IS 'Unique registration identifier (UUID)';
COMMENT ON COLUMN events.event_registrations.event_id IS 'Reference to the event';
COMMENT ON COLUMN events.event_registrations.member_id IS 'Reference to the registered member';
COMMENT ON COLUMN events.event_registrations.si_card_number IS 'SI (SportIdent) card number used for the event (nullable: SI may be unused or optional for the event, or the member rents a card)';
COMMENT ON COLUMN events.event_registrations.category_id IS 'Reference to events.event_categories.id (nullable: null when event has no categories, or orphaned when the category was later removed from the event — no FK constraint so the row is preserved either way)';
COMMENT ON COLUMN events.event_registrations.registered_at IS 'Timestamp when member registered for the event';
COMMENT ON COLUMN events.event_registrations.transport_requested_at IS 'When the member asked to use the event''s transport; absent when the member did not ask; retained but not shown when the offer is off';
COMMENT ON COLUMN events.event_registrations.transport_car_id IS 'Car the member is seated in as a passenger (nullable: not seated); kept while the transport mode hides the cars';
COMMENT ON COLUMN events.event_registrations.accommodation_requested_at IS 'When the member asked to use the event''s shared accommodation; absent when the member did not ask; retained but not shown when the offer is off';
COMMENT ON COLUMN events.event_registrations.wants_to_rent_si IS 'Member asked to rent an SI card for the event; retained but not shown when the event does not allow rental';
COMMENT ON COLUMN events.event_registrations.internal_note IS 'Free-text remark for the club only (nullable)';
COMMENT ON COLUMN events.event_registrations.oris_note IS 'Free-text remark for the organiser''s ORIS entry (nullable)';
COMMENT ON COLUMN events.event_registrations.excuse_reason IS 'Reason of the excuse given after the registration deadline (nullable: not excused)';
COMMENT ON COLUMN events.event_registrations.excused_at IS 'Time the registration was excused (nullable: not excused)';
COMMENT ON COLUMN events.event_registrations.present IS 'Member is checked in the event''s roll-call';

-- ============================================================================
-- 6b. EVENT_COORDINATORS TABLE
-- Join table for the ordered collection of member coordinators per event.
-- position preserves insertion order, enabling LinkedHashSet reconstruction on load.
-- ============================================================================

CREATE TABLE events.event_coordinators
(
    event_id  UUID     NOT NULL REFERENCES events.events (id) ON DELETE CASCADE,
    member_id UUID     NOT NULL REFERENCES members.members (id) ON DELETE CASCADE,
    position  SMALLINT NOT NULL,
    PRIMARY KEY (event_id, member_id)
);

-- Index for coordinator-based event filtering (used in iterace 4)
CREATE INDEX idx_event_coordinators_member_id ON events.event_coordinators (member_id);

-- Comments for event_coordinators
COMMENT ON TABLE events.event_coordinators IS 'Ordered list of member coordinators per event; position preserves insertion order';
COMMENT ON COLUMN events.event_coordinators.event_id IS 'Reference to the event';
COMMENT ON COLUMN events.event_coordinators.member_id IS 'Reference to the coordinating member';
COMMENT ON COLUMN events.event_coordinators.position IS 'Zero-based insertion order; used to restore LinkedHashSet ordering on load';

-- ============================================================================
-- 6c. EVENT_CATEGORIES TABLE
-- Race categories available at an event. Category id is the primary key (not a
-- synthetic position/sequence) so that renaming a category preserves its identity
-- and every event_registrations row that already points at it by category id.
-- ============================================================================

CREATE TABLE events.event_categories
(
    id           UUID          PRIMARY KEY,
    event_id     UUID          NOT NULL REFERENCES events.events (id) ON DELETE CASCADE,

    -- ORIS EventClass.id pairing key for sync matching; null for manually added categories
    oris_id      VARCHAR(50)   NULL,

    name         VARCHAR(50)   NOT NULL,

    -- Optional category-specific fee overriding the event's base_entry_fee
    fee_amount   DECIMAL(10, 2) NULL,
    fee_currency CHAR(3)        NULL,

    CONSTRAINT uq_event_categories_event_id_name UNIQUE (event_id, name),

    -- Defense-in-depth for Event.validateCategories(): mirrors the aggregate invariant that
    -- oris_id must be unique per event when present. A plain UNIQUE constraint (rather than a
    -- partial/filtered index) is used because H2 and PostgreSQL both already treat NULL as
    -- distinct-from-NULL under standard UNIQUE semantics, so multiple manually-added categories
    -- (oris_id = NULL) never conflict with each other.
    CONSTRAINT uq_event_categories_event_id_oris_id UNIQUE (event_id, oris_id)
);

-- Index for event-scoped category lookups
CREATE INDEX idx_event_categories_event_id ON events.event_categories (event_id);

-- Comments for event_categories
COMMENT ON TABLE events.event_categories IS 'Race categories offered at an event; stable identity independent of display name';
COMMENT ON COLUMN events.event_categories.id IS 'Category identifier (UUID), referenced by event_registrations.category_id';
COMMENT ON COLUMN events.event_categories.event_id IS 'Reference to the owning event';
COMMENT ON COLUMN events.event_categories.oris_id IS 'ORIS EventClass.id pairing key for sync matching; null for categories added manually';
COMMENT ON COLUMN events.event_categories.name IS 'Display name of the category (e.g. M21, W35, D10)';
COMMENT ON COLUMN events.event_categories.fee_amount IS 'Category-specific entry fee amount; null means the event base_entry_fee applies';
COMMENT ON COLUMN events.event_categories.fee_currency IS 'Category-specific entry fee currency (ISO 4217); null when fee_amount is null';

-- ============================================================================
-- 8. CALENDAR_ITEMS TABLE
-- Stores calendar items (manual and event-linked)
-- ============================================================================

CREATE TABLE calendar.calendar_items
(
    id               UUID         PRIMARY KEY,
    kind             VARCHAR(32)  NOT NULL DEFAULT 'EVENT_DATE',
    name             VARCHAR(200) NOT NULL,
    description      TEXT         NULL,
    start_date       DATE         NOT NULL,
    end_date         DATE         NOT NULL,
    event_id         UUID         NULL, -- REFERENCES events.events (id) ON DELETE SET NULL,

    -- Audit fields
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       VARCHAR(100) NOT NULL,
    modified_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_modified_by VARCHAR(100) NOT NULL,
    version          BIGINT       NOT NULL DEFAULT 0
);

-- Indexes for calendar_items
CREATE INDEX idx_calendar_items_date_range ON calendar.calendar_items (start_date, end_date);
CREATE INDEX idx_calendar_items_event_id ON calendar.calendar_items (event_id);

-- Comments for calendar_items
COMMENT ON TABLE calendar.calendar_items IS 'Stores calendar items (manual and event-linked)';
COMMENT ON COLUMN calendar.calendar_items.id IS 'Unique calendar item identifier (UUID)';
COMMENT ON COLUMN calendar.calendar_items.kind IS 'Discriminator: MANUAL or EVENT_DATE (single-table inheritance)';
COMMENT ON COLUMN calendar.calendar_items.name IS 'Calendar item name (event name for linked items)';
COMMENT ON COLUMN calendar.calendar_items.description IS 'Calendar item description (location + organizer + website for linked items)';
COMMENT ON COLUMN calendar.calendar_items.start_date IS 'Start date of the calendar item';
COMMENT ON COLUMN calendar.calendar_items.end_date IS 'End date of the calendar item (same as start_date for single-day items)';
COMMENT ON COLUMN calendar.calendar_items.event_id IS 'Reference to linked event (NULL for manual items, ON DELETE SET NULL)';
COMMENT ON COLUMN calendar.calendar_items.created_at IS 'Timestamp when calendar item was created';
COMMENT ON COLUMN calendar.calendar_items.created_by IS 'User who created the calendar item';
COMMENT ON COLUMN calendar.calendar_items.modified_at IS 'Timestamp when calendar item was last modified';
COMMENT ON COLUMN calendar.calendar_items.last_modified_by IS 'User who last modified the calendar item';
COMMENT ON COLUMN calendar.calendar_items.version IS 'Optimistic locking version';

-- ============================================================================
-- 9. BIRTH_NUMBER_AUDIT_LOG TABLE
-- GDPR audit trail for birth number (rodné číslo) access and modification
-- ============================================================================

CREATE TABLE members.birth_number_audit_log
(
    id          UUID PRIMARY KEY,
    user_id     UUID         NOT NULL,
    member_id   UUID         NOT NULL,
    action      VARCHAR(30)  NOT NULL,
    occurred_at TIMESTAMP    NOT NULL
);

-- Indexes for birth_number_audit_log
CREATE INDEX idx_bn_audit_member_id ON members.birth_number_audit_log (member_id);
CREATE INDEX idx_bn_audit_user_id ON members.birth_number_audit_log (user_id);
CREATE INDEX idx_bn_audit_occurred_at ON members.birth_number_audit_log (occurred_at);

-- Comments for birth_number_audit_log
COMMENT ON TABLE members.birth_number_audit_log IS 'GDPR-compliant audit trail for birth number (rodné číslo) access and modification';
COMMENT ON COLUMN members.birth_number_audit_log.user_id IS 'ID of the user who accessed or modified the birth number';
COMMENT ON COLUMN members.birth_number_audit_log.member_id IS 'ID of the member whose birth number was accessed or modified (no FK – audit records are retained after member deletion)';
COMMENT ON COLUMN members.birth_number_audit_log.action IS 'Action type: VIEW_BIRTH_NUMBER or MODIFY_BIRTH_NUMBER';
COMMENT ON COLUMN members.birth_number_audit_log.occurred_at IS 'Timestamp when the action occurred';

-- ============================================================================
-- 9a. LEGAL_GUARDIANS TABLE
-- Legal guardians who are not club members (a user is either a Member or a LegalGuardian, never both)
-- id is the common.users id (no FK, like members.members), so a promoted guardian keeps the same UserId as the new Member
-- ============================================================================

CREATE TABLE members.legal_guardians
(
    id          UUID PRIMARY KEY,
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    phone       VARCHAR(50)  NOT NULL,

    -- Audit fields
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    modified_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_legal_guardians_last_name ON members.legal_guardians (last_name);

COMMENT ON TABLE members.legal_guardians IS 'Legal guardians who are not club members; e-mail and phone are always present';
COMMENT ON COLUMN members.legal_guardians.id IS 'Same UUID as common.users.id (login name is a generated EXTnnnn number)';

-- Series for the EXTnnnn login numbers of non-member legal guardians; numbers are never reused
CREATE SEQUENCE members.legal_guardian_login_number_seq START WITH 1 INCREMENT BY 1;

-- ============================================================================
-- 14. USER_GROUPS TABLE
-- Unified table for all group types (FREE = FreeGroup, TRAINING = TrainingGroup, LEGAL_GUARDIAN = LegalGuardianGroup)
-- The type column acts as a discriminator to separate groups by their aggregate type.
-- age_range_min/max are used only by TRAINING groups; NULL for FREE and LEGAL_GUARDIAN groups.
-- delegated_authorities is used only by FREE groups (fixed at creation); NULL = delegates nothing.
-- ============================================================================

CREATE TABLE groups.user_groups
(
    id            UUID         NOT NULL PRIMARY KEY,
    type          VARCHAR(20)  NOT NULL,
    name          VARCHAR(200) NOT NULL,
    age_range_min INT          NULL,
    age_range_max INT          NULL,
    delegated_authorities VARCHAR(500) NULL,

    -- Audit fields
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(100) NOT NULL,
    modified_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by   VARCHAR(100) NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT chk_user_groups_type CHECK (type IN ('FREE', 'TRAINING', 'LEGAL_GUARDIAN'))
);

-- Indexes for user_groups
CREATE INDEX idx_user_groups_type ON groups.user_groups (type);
CREATE INDEX idx_user_groups_name ON groups.user_groups (name);
CREATE INDEX idx_user_groups_training_age ON groups.user_groups (type, age_range_min, age_range_max);

-- Comments for user_groups
COMMENT ON TABLE groups.user_groups IS 'Unified table for all group aggregate types: FREE (FreeGroup), TRAINING (TrainingGroup), LEGAL_GUARDIAN (LegalGuardianGroup)';
COMMENT ON COLUMN groups.user_groups.type IS 'Discriminator: FREE = invitation-based members group, TRAINING = age-range training group, LEGAL_GUARDIAN = legal guardian group';
COMMENT ON COLUMN groups.user_groups.age_range_min IS 'Minimum age (inclusive) — populated only for TRAINING groups';
COMMENT ON COLUMN groups.user_groups.age_range_max IS 'Maximum age (inclusive) — populated only for TRAINING groups';
COMMENT ON COLUMN groups.user_groups.delegated_authorities IS 'Comma-separated authority values the owners of a FREE group hold over its members — populated only for FREE groups, fixed at creation';

-- ============================================================================
-- 15. USER_GROUP_OWNERS TABLE
-- Maps owners/trainers/legal guardians to their group (role depends on the group type).
-- ============================================================================

CREATE TABLE groups.user_group_owners
(
    user_group_id UUID NOT NULL REFERENCES groups.user_groups (id) ON DELETE CASCADE,
    owner_id      UUID NOT NULL,
    PRIMARY KEY (user_group_id, owner_id)
);

-- Indexes for user_group_owners
CREATE INDEX idx_user_group_owners_group_id ON groups.user_group_owners (user_group_id);
CREATE INDEX idx_user_group_owners_owner_id ON groups.user_group_owners (owner_id);

-- Comments for user_group_owners
COMMENT ON TABLE groups.user_group_owners IS 'Owners/trainers/legal guardians per group — interpretation depends on the group type';

-- ============================================================================
-- 16. USER_GROUP_MEMBERS TABLE
-- Maps members to groups with join timestamp, shared across all group types.
-- ============================================================================

CREATE TABLE groups.user_group_members
(
    user_group_id UUID      NOT NULL REFERENCES groups.user_groups (id) ON DELETE CASCADE,
    member_id     UUID      NOT NULL,
    joined_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_group_id, member_id)
);

-- Indexes for user_group_members
CREATE INDEX idx_user_group_members_group_id ON groups.user_group_members (user_group_id);
CREATE INDEX idx_user_group_members_member_id ON groups.user_group_members (member_id);

-- Comments for user_group_members
COMMENT ON TABLE groups.user_group_members IS 'Members of any group type with join timestamp';
COMMENT ON COLUMN groups.user_group_members.joined_at IS 'Timestamp when the member was added to the group';

-- ============================================================================
-- 17. USER_GROUP_INVITATIONS TABLE
-- Membership invitations — used only by FREE (FreeGroup) groups.
-- ============================================================================

CREATE TABLE groups.user_group_invitations
(
    id                   UUID        NOT NULL PRIMARY KEY,
    user_group_id        UUID        NOT NULL REFERENCES groups.user_groups (id) ON DELETE CASCADE,
    invited_member_id    UUID        NOT NULL,
    invited_by_member_id UUID        NOT NULL,
    status               VARCHAR(20) NOT NULL,
    created_at           TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancelled_at         TIMESTAMP   NULL,
    cancelled_by         UUID        NULL,
    cancellation_reason  VARCHAR(500) NULL
);

-- Indexes for user_group_invitations
CREATE INDEX idx_user_group_invitations_group_id ON groups.user_group_invitations (user_group_id);
CREATE INDEX idx_user_group_invitations_invited_member_status ON groups.user_group_invitations (invited_member_id, status);

-- Comments for user_group_invitations
COMMENT ON TABLE groups.user_group_invitations IS 'Membership invitations for FREE (FreeGroup) groups';
COMMENT ON COLUMN groups.user_group_invitations.status IS 'Invitation status: PENDING, ACCEPTED, REJECTED, CANCELLED';
COMMENT ON COLUMN groups.user_group_invitations.cancelled_at IS 'Timestamp when the invitation was cancelled';
COMMENT ON COLUMN groups.user_group_invitations.cancelled_by IS 'MemberId of the member who cancelled the invitation';
COMMENT ON COLUMN groups.user_group_invitations.cancellation_reason IS 'Optional free-text reason for cancellation';

-- ============================================================================
-- 24. CATEGORY_PRESETS TABLE
-- Reusable category preset templates for events
-- ============================================================================

CREATE TABLE events.category_presets
(
    id          UUID         NOT NULL PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    categories  VARCHAR(2000) NULL,

    -- Audit fields
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    modified_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0
);

-- Indexes for category_presets
CREATE INDEX idx_category_presets_name ON events.category_presets (name);

-- Comments for category_presets
COMMENT ON TABLE events.category_presets IS 'Reusable category preset templates for events (copy-on-apply, no link maintained)';
COMMENT ON COLUMN events.category_presets.categories IS 'Comma-separated category names (e.g. "M21,W35,D10"; null means empty preset)';

-- ============================================================================
-- 25. CALENDAR_FEED_TOKEN TABLE
-- Per-user personal access token for iCalendar feed authentication.
-- Owned by the calendar module — User aggregate in common.users is not modified.
-- ============================================================================

CREATE TABLE calendar.calendar_feed_token
(
    user_id     UUID         NOT NULL PRIMARY KEY REFERENCES common.users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(255) NOT NULL,
    token_lookup VARCHAR(16) NOT NULL,
    last_set_at TIMESTAMP    NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0
);

-- Indexed lookup: find token row by non-secret prefix before bcrypt comparison (O(1), no full-table scan)
CREATE INDEX idx_calendar_feed_token_lookup ON calendar.calendar_feed_token (token_lookup);

-- Comments for calendar_feed_token
COMMENT ON TABLE calendar.calendar_feed_token IS 'Per-user PAT for iCalendar feed. One row per user (upsert on regenerate). Owned by the calendar module.';
COMMENT ON COLUMN calendar.calendar_feed_token.user_id IS 'Owner user ID — primary key (single token per user)';
COMMENT ON COLUMN calendar.calendar_feed_token.token_hash IS 'BCrypt/Argon2 hash of the raw token (never stored plain)';
COMMENT ON COLUMN calendar.calendar_feed_token.token_lookup IS 'Non-secret 8-char prefix of the raw base64url token, used for indexed pre-filter before bcrypt comparison';
COMMENT ON COLUMN calendar.calendar_feed_token.last_set_at IS 'When the token was last generated or regenerated';

-- ============================================================================
-- 26. MEMBER_ACCOUNT TABLE
-- Financial account for each club member (1:1 with members).
-- Account is created automatically when a member is registered.
-- Owned by the finance module — members table is not modified.
-- ============================================================================

CREATE TABLE finance.member_account
(
    member_id         UUID           NOT NULL PRIMARY KEY,
    balance_amount    DECIMAL(19, 4) NOT NULL DEFAULT 0,
    balance_currency  CHAR(3)        NOT NULL DEFAULT 'CZK',
    created_at        TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version           BIGINT         NOT NULL DEFAULT 0
);

COMMENT ON TABLE finance.member_account IS 'Financial prepaid account per club member (1:1). Owned by the finance module.';
COMMENT ON COLUMN finance.member_account.member_id IS 'Primary key — equals members.id (shared identity, no FK constraint across module boundary)';
COMMENT ON COLUMN finance.member_account.balance_amount IS 'Current cached balance (sum of all transaction amounts); positive = credit, negative = debt';
COMMENT ON COLUMN finance.member_account.balance_currency IS 'ISO 4217 currency code (v1: CZK only)';

-- ============================================================================
-- 27. FINANCE_TRANSACTION TABLE
-- Append-only ledger of transactions for each member's financial account.
-- Owned by the finance module.
-- ============================================================================

CREATE TABLE finance.finance_transaction
(
    id                      UUID           NOT NULL PRIMARY KEY,
    member_account_id       UUID           NOT NULL REFERENCES finance.member_account (member_id),
    type                    VARCHAR(20)    NOT NULL,
    amount                  DECIMAL(19, 4) NOT NULL,
    currency                CHAR(3)        NOT NULL DEFAULT 'CZK',
    note                    TEXT,
    recorded_at             TIMESTAMP      NOT NULL,
    occurred_at             DATE           NOT NULL,
    recorded_by_user_id     UUID           NOT NULL,
    reverses_transaction_id UUID           NULL
);

-- Lookup index: history ordered by occurred_at DESC
CREATE INDEX idx_finance_transaction_account_occurred ON finance.finance_transaction (member_account_id, occurred_at DESC);

-- Prevents the same transaction from being reversed twice.
-- H2 treats multiple NULLs as distinct in UNIQUE constraints (unlike some other databases),
-- so a plain UNIQUE index works for both H2 (dev/test) and PostgreSQL (production).
-- Domain layer enforces this invariant as well (TransactionAlreadyReversedException).
CREATE UNIQUE INDEX idx_finance_transaction_reverses_unique ON finance.finance_transaction (reverses_transaction_id);

COMMENT ON TABLE finance.finance_transaction IS 'Append-only ledger of financial transactions per member account. Owned by the finance module.';
COMMENT ON COLUMN finance.finance_transaction.type IS 'Transaction type: DEPOSIT (positive, credit) or OTHER (negative, debit)';
COMMENT ON COLUMN finance.finance_transaction.amount IS 'Signed amount: DEPOSIT > 0, OTHER < 0';
COMMENT ON COLUMN finance.finance_transaction.recorded_at IS 'Server timestamp when the entry was recorded (audit, immutable)';
COMMENT ON COLUMN finance.finance_transaction.occurred_at IS 'Date when the underlying financial event occurred (entered by finance manager)';
COMMENT ON COLUMN finance.finance_transaction.reverses_transaction_id IS 'If set, this transaction is a reversal of the referenced transaction';

-- ============================================================================
-- 28. MEMBERSHIP_FEE_TYPE TABLE
-- Catalog of membership fee type templates (MembershipFeeType aggregate root).
-- Editable at any time; published types keep a snapshot (membership_fee_group).
-- ============================================================================

CREATE TABLE membershipfees.membership_fee_type
(
    id                    UUID           NOT NULL PRIMARY KEY,
    name                  VARCHAR(200)   NOT NULL,
    yearly_fee_amount     DECIMAL(19, 4) NOT NULL,
    yearly_fee_currency   VARCHAR(3)     NOT NULL DEFAULT 'CZK',
    created_at            TIMESTAMP      NULL,
    created_by            VARCHAR(255)   NULL,
    modified_at           TIMESTAMP      NULL,
    modified_by           VARCHAR(255)   NULL,
    version               BIGINT         NOT NULL DEFAULT 0
);

-- Comments for membership_fee_type
COMMENT ON TABLE membershipfees.membership_fee_type IS 'Catalog of membership fee type templates. Editable; published types snapshot this into membership_fee_group.';
COMMENT ON COLUMN membershipfees.membership_fee_type.yearly_fee_amount IS 'Annual membership fee for this type';
COMMENT ON COLUMN membershipfees.membership_fee_type.yearly_fee_currency IS 'ISO 4217 currency code (default CZK)';

-- ============================================================================
-- 29. MEMBERSHIP_PAYMENT_RULE TABLE
-- Co-payment rules owned by a MembershipFeeType (value objects).
-- Key: (membership_fee_type_id, event_type_id, ranking_short_name) — unique per type.
-- ============================================================================

CREATE TABLE membershipfees.membership_payment_rule
(
    id                       UUID        NOT NULL PRIMARY KEY,
    membership_fee_type_id   UUID        NOT NULL REFERENCES membershipfees.membership_fee_type (id) ON DELETE CASCADE,
    event_type_id            UUID        NOT NULL,
    ranking_short_name       VARCHAR(100) NOT NULL,
    rule_type                VARCHAR(20) NOT NULL,
    rule_percentage          INT         NULL,
    rule_fixed_amount        DECIMAL(19, 4) NULL,
    rule_fixed_currency      VARCHAR(3)  NULL,

    CONSTRAINT uk_membership_payment_rule UNIQUE (membership_fee_type_id, event_type_id, ranking_short_name),
    CONSTRAINT chk_membership_payment_rule_type CHECK (rule_type IN ('PERCENTAGE', 'FIXED_AMOUNT'))
);

-- Indexes for membership_payment_rule
CREATE INDEX idx_membership_payment_rule_type ON membershipfees.membership_payment_rule (membership_fee_type_id);

-- Comments for membership_payment_rule
COMMENT ON TABLE membershipfees.membership_payment_rule IS 'Co-payment rules per (event_type, ranking) combination within a fee type template';
COMMENT ON COLUMN membershipfees.membership_payment_rule.event_type_id IS 'Reference to EventType aggregate (no FK — cross-module value object reference)';
COMMENT ON COLUMN membershipfees.membership_payment_rule.ranking_short_name IS 'Ranking short name as natural key (e.g. A, B, LOB); no FK until ranking table exists';
COMMENT ON COLUMN membershipfees.membership_payment_rule.rule_type IS 'PERCENTAGE: percent of base entry fee; FIXED_AMOUNT: fixed amount added to entry fee';
COMMENT ON COLUMN membershipfees.membership_payment_rule.rule_percentage IS 'Percentage value (0-100+) — populated only when rule_type = PERCENTAGE';
COMMENT ON COLUMN membershipfees.membership_payment_rule.rule_fixed_amount IS 'Fixed amount — populated only when rule_type = FIXED_AMOUNT';
COMMENT ON COLUMN membershipfees.membership_payment_rule.rule_fixed_currency IS 'Currency for fixed amount — populated only when rule_type = FIXED_AMOUNT';

-- ============================================================================
-- 30. FEE_YEAR_PUBLICATION TABLE
-- Published set of fee levels for a calendar year (FeeSelectionCampaign aggregate root).
-- One publication per year; owns the voting deadline for all levels in that year.
-- ============================================================================

CREATE TABLE membershipfees.fee_selection_campaign
(
    id                      UUID    NOT NULL PRIMARY KEY,
    publication_year        INT     NOT NULL,
    voting_deadline         DATE    NOT NULL,
    deadline_processed_at   TIMESTAMP NULL,
    created_at              TIMESTAMP NULL,
    created_by              VARCHAR(255) NULL,
    modified_at             TIMESTAMP NULL,
    modified_by             VARCHAR(255) NULL,
    version                 BIGINT  NOT NULL DEFAULT 0,

    CONSTRAINT uk_fee_selection_campaign_year UNIQUE (publication_year)
);

-- Comments for fee_selection_campaign
COMMENT ON TABLE membershipfees.fee_selection_campaign IS 'Published fee level set for a calendar year with a single voting deadline';
COMMENT ON COLUMN membershipfees.fee_selection_campaign.publication_year IS 'Calendar year this publication applies to (unique)';
COMMENT ON COLUMN membershipfees.fee_selection_campaign.voting_deadline IS 'Deadline by which members must choose their level';
COMMENT ON COLUMN membershipfees.fee_selection_campaign.deadline_processed_at IS 'Timestamp when the post-deadline scheduler ran (null until processed)';

-- ============================================================================
-- 31. FEE_SELECTION_CAMPAIGN_LEVEL TABLE
-- Join table: FeeSelectionCampaign → MembershipFeeGroup references.
-- ============================================================================

CREATE TABLE membershipfees.fee_selection_campaign_level
(
    fee_selection_campaign_id UUID NOT NULL REFERENCES membershipfees.fee_selection_campaign (id) ON DELETE CASCADE,
    membership_fee_group_id UUID NOT NULL,
    PRIMARY KEY (fee_selection_campaign_id, membership_fee_group_id)
);

-- Comments for fee_selection_campaign_level
COMMENT ON TABLE membershipfees.fee_selection_campaign_level IS 'Links a FeeSelectionCampaign to its published MembershipFeeGroup instances';
COMMENT ON COLUMN membershipfees.fee_selection_campaign_level.membership_fee_group_id IS 'Reference to MembershipFeeGroup (no FK — same-module reference managed by aggregate)';

-- ============================================================================
-- 32. MEMBERSHIP_FEE_GROUP TABLE
-- Published fee level for one year (MembershipFeeGroup aggregate root).
-- Holds a snapshot of the level template at publication time plus membership records.
-- ============================================================================

CREATE TABLE membershipfees.membership_fee_group
(
    id                              UUID           NOT NULL PRIMARY KEY,
    source_type_id                  UUID           NOT NULL REFERENCES membershipfees.membership_fee_type (id),
    name                            VARCHAR(200)   NOT NULL,
    group_year                      INT            NOT NULL,
    yearly_fee_snapshot_amount      DECIMAL(19, 4) NOT NULL,
    yearly_fee_snapshot_currency    VARCHAR(3)     NOT NULL DEFAULT 'CZK',
    status                          VARCHAR(20)    NOT NULL DEFAULT 'EDITABLE',
    created_at                      TIMESTAMP NULL,
    created_by                      VARCHAR(255) NULL,
    modified_at                     TIMESTAMP NULL,
    modified_by                     VARCHAR(255) NULL,
    version                         BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT chk_membership_fee_group_status CHECK (status IN ('EDITABLE', 'FROZEN'))
);

-- Indexes for membership_fee_group
CREATE INDEX idx_membership_fee_group_year ON membershipfees.membership_fee_group (group_year);
CREATE INDEX idx_membership_fee_group_source_type ON membershipfees.membership_fee_group (source_type_id);

-- Comments for membership_fee_group
COMMENT ON TABLE membershipfees.membership_fee_group IS 'Snapshot of a fee level for a specific year; contains membership records for member choices';
COMMENT ON COLUMN membershipfees.membership_fee_group.source_type_id IS 'Fee type template this snapshot was created from (for D8: previous-year default lookup)';
COMMENT ON COLUMN membershipfees.membership_fee_group.name IS 'Snapshot of the level name at publication time';
COMMENT ON COLUMN membershipfees.membership_fee_group.group_year IS 'Calendar year this group applies to';
COMMENT ON COLUMN membershipfees.membership_fee_group.yearly_fee_snapshot_amount IS 'Snapshot of the yearly fee at publication time; immutable after FROZEN';
COMMENT ON COLUMN membershipfees.membership_fee_group.status IS 'EDITABLE: snapshot can be changed before voting deadline; FROZEN: locked after deadline';

-- ============================================================================
-- 33. MEMBERSHIP_FEE_GROUP_RULE_SNAPSHOT TABLE
-- Snapshot of co-payment rules for a published MembershipFeeGroup (MembershipPaymentRuleSnapshot value objects).
-- ============================================================================

CREATE TABLE membershipfees.membership_fee_group_rule_snapshot
(
    id                      UUID        NOT NULL PRIMARY KEY,
    membership_fee_group_id UUID        NOT NULL REFERENCES membershipfees.membership_fee_group (id) ON DELETE CASCADE,
    event_type_id           UUID        NOT NULL,
    ranking_short_name      VARCHAR(100) NOT NULL,
    rule_type               VARCHAR(20) NOT NULL,
    rule_percentage         INT         NULL,
    rule_fixed_amount       DECIMAL(19, 4) NULL,
    rule_fixed_currency     VARCHAR(3)  NULL,

    CONSTRAINT uk_membership_fee_group_rule_snapshot UNIQUE (membership_fee_group_id, event_type_id, ranking_short_name),
    CONSTRAINT chk_membership_fee_group_rule_snapshot_type CHECK (rule_type IN ('PERCENTAGE', 'FIXED_AMOUNT'))
);

-- Indexes for membership_fee_group_rule_snapshot
CREATE INDEX idx_membership_fee_group_rule_snapshot_group ON membershipfees.membership_fee_group_rule_snapshot (membership_fee_group_id);

-- Comments for membership_fee_group_rule_snapshot
COMMENT ON TABLE membershipfees.membership_fee_group_rule_snapshot IS 'Snapshot of co-payment rules copied from the level template at publication time; independent of catalog changes';
COMMENT ON COLUMN membershipfees.membership_fee_group_rule_snapshot.event_type_id IS 'Reference to EventType (no FK — cross-module value object reference)';
COMMENT ON COLUMN membershipfees.membership_fee_group_rule_snapshot.ranking_short_name IS 'Ranking short name as natural key; no FK until ranking table exists (D3)';

-- ============================================================================
-- 34. FEE_GROUP_MEMBERSHIP TABLE
-- Member's choice or admin assignment to a MembershipFeeGroup for a year (FeeGroupMembership value objects).
-- ============================================================================

CREATE TABLE membershipfees.membership_fee_group_members
(
    id                      UUID        NOT NULL PRIMARY KEY,
    membership_fee_group_id UUID        NOT NULL REFERENCES membershipfees.membership_fee_group (id) ON DELETE CASCADE,
    member_id               UUID        NOT NULL,
    joined_at               DATE        NOT NULL,
    assignment_source       VARCHAR(20) NOT NULL,
    assigned_by             UUID        NULL,

    CONSTRAINT uk_membership_fee_group_members UNIQUE (membership_fee_group_id, member_id),
    CONSTRAINT chk_membership_fee_group_members_source CHECK (assignment_source IN ('MEMBER_CHOICE', 'ADMIN_ASSIGNMENT'))
);

-- Indexes for membership_fee_group_members
CREATE INDEX idx_membership_fee_group_members_group ON membershipfees.membership_fee_group_members (membership_fee_group_id);
CREATE INDEX idx_membership_fee_group_members_member ON membershipfees.membership_fee_group_members (member_id);

-- Comments for membership_fee_group_members
COMMENT ON TABLE membershipfees.membership_fee_group_members IS 'Records which members chose (or were assigned to) a fee level for a given year';
COMMENT ON COLUMN membershipfees.membership_fee_group_members.member_id IS 'Reference to Member aggregate (no FK — cross-module value object reference)';
COMMENT ON COLUMN membershipfees.membership_fee_group_members.joined_at IS 'Date the member was added to this fee group';
COMMENT ON COLUMN membershipfees.membership_fee_group_members.assignment_source IS 'MEMBER_CHOICE: member self-selected; ADMIN_ASSIGNMENT: assigned by admin (e.g. emergency assignment after deadline)';
COMMENT ON COLUMN membershipfees.membership_fee_group_members.assigned_by IS 'MemberId of the admin who performed an ADMIN_ASSIGNMENT; null for MEMBER_CHOICE';

-- ============================================================================
-- 35. YEARLY_FEE_CHARGE_MARKER TABLE
-- Idempotency marker preventing double-charging of yearly membership fee (D6).
-- Primary key on (member_id, year) ensures at-most-once per member per year.
-- ============================================================================

CREATE TABLE membershipfees.yearly_fee_charge_marker
(
    member_id    UUID      NOT NULL,
    charge_year  INT       NOT NULL,
    charged_at   TIMESTAMP NOT NULL,
    PRIMARY KEY (member_id, charge_year)
);

-- Comments for yearly_fee_charge_marker
COMMENT ON TABLE membershipfees.yearly_fee_charge_marker IS 'Idempotency guard: prevents double-posting the yearly membership fee for a (member, year) pair (D6)';
COMMENT ON COLUMN membershipfees.yearly_fee_charge_marker.member_id IS 'Reference to Member aggregate (no FK — cross-module value object reference)';
COMMENT ON COLUMN membershipfees.yearly_fee_charge_marker.charge_year IS 'Calendar year for which the yearly fee was charged';
COMMENT ON COLUMN membershipfees.yearly_fee_charge_marker.charged_at IS 'Timestamp when the fee was successfully posted to finance module';

-- ============================================================================
-- 36. MEMBER_REGISTRATION_BLOCK TABLE
-- Persists registration blocks applied as sanctions for members who missed the
-- fee selection deadline. A row means the member is currently blocked from
-- registering for new events. Rows are deleted when the sanction is lifted.
-- Owned by the events module.
-- ============================================================================

CREATE TABLE events.member_registration_block
(
    member_id  UUID      NOT NULL,
    blocked_at TIMESTAMP NOT NULL,
    PRIMARY KEY (member_id)
);

-- Comments for member_registration_block
COMMENT ON TABLE events.member_registration_block IS 'Active event-registration blocks for members who missed the fee selection deadline. Owned by the events module.';
COMMENT ON COLUMN events.member_registration_block.member_id IS 'Reference to Member aggregate (no FK — cross-module value object reference)';
COMMENT ON COLUMN events.member_registration_block.blocked_at IS 'Timestamp when the block was applied';

-- ============================================================================
-- 37. SYNC_RECORD TABLE
-- The synchronisation state of one Klabis entity against one external system
-- (openspec/changes/add-bidirectional-sync-engine/design.md D13, D19).
-- Projection columns are TEXT and encrypted (EncryptedString); hash columns are
-- plaintext — hashes cover the whole projection only, never a single field.
-- baseline_external_* are populated only while an accepted divergence stands, so the
-- common case (identical baseline halves) costs no extra encrypted payload.
-- ============================================================================

CREATE TABLE sync.sync_record
(
    id                        UUID         NOT NULL PRIMARY KEY,
    entity_type               VARCHAR(50)  NOT NULL,
    entity_id                 VARCHAR(100) NOT NULL,
    external_system           VARCHAR(50)  NOT NULL,
    external_id               VARCHAR(200) NOT NULL,
    status                    VARCHAR(20)  NOT NULL,

    baseline_local_projection TEXT         NULL,
    baseline_local_hash       VARCHAR(64)  NULL,
    baseline_external_projection TEXT      NULL,
    baseline_external_hash    VARCHAR(64)  NULL,

    local_projection          TEXT         NULL,
    local_hash                VARCHAR(64)  NULL,
    external_projection       TEXT         NULL,
    external_hash             VARCHAR(64)  NULL,

    external_version_token    VARCHAR(200) NULL,

    claimed_at                TIMESTAMP    NULL,

    acknowledged_local_hash   VARCHAR(64)  NULL,
    acknowledged_external_hash VARCHAR(64) NULL,
    acknowledged_at           TIMESTAMP    NULL,
    acknowledged_by           VARCHAR(100) NULL,

    last_successful_sync_at   TIMESTAMP    NULL,
    last_direction            VARCHAR(20)  NULL,
    retired_at                TIMESTAMP    NULL,

    -- Audit fields
    created_at                TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by                VARCHAR(100) NOT NULL,
    modified_at                TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by                VARCHAR(100) NOT NULL,
    version                    BIGINT      NOT NULL DEFAULT 0,

    CONSTRAINT uq_sync_record_target UNIQUE (entity_type, entity_id, external_system),
    CONSTRAINT uq_sync_record_external UNIQUE (external_system, external_id, entity_type)
);

-- Comments for sync_record
COMMENT ON TABLE sync.sync_record IS 'Synchronisation state of one Klabis entity against one external system';
COMMENT ON COLUMN sync.sync_record.entity_id IS 'Opaque entity identifier — the engine depends on no module''s identifier type';
COMMENT ON COLUMN sync.sync_record.baseline_local_projection IS 'Encrypted at rest via EncryptedString converters (design.md D13)';
COMMENT ON COLUMN sync.sync_record.baseline_external_projection IS 'Populated only while an accepted divergence stands (D6); null otherwise';
COMMENT ON COLUMN sync.sync_record.local_hash IS 'Plaintext digest of the whole local projection — never a per-field digest (D13)';

-- Backs the nightly full pass (design.md D10, D17): every non-retired record.
CREATE INDEX idx_sync_record_status ON sync.sync_record (status);

-- ============================================================================
-- 38. SYNC_ATTEMPT TABLE
-- Append-only audit trail (design.md D15). Holds hashes only, never projections, so
-- payload data lives in exactly one table.
-- ============================================================================

CREATE TABLE sync.sync_attempt
(
    id              UUID         NOT NULL PRIMARY KEY,
    sync_record_id  UUID         NOT NULL,
    started_at      TIMESTAMP    NOT NULL,
    trigger         VARCHAR(20)  NOT NULL,
    direction       VARCHAR(20)  NULL,
    outcome         VARCHAR(20)  NOT NULL,
    local_hash      VARCHAR(64)  NULL,
    external_hash   VARCHAR(64)  NULL,
    failure_reason  VARCHAR(2000) NULL,
    acting_user     VARCHAR(100) NULL,

    CONSTRAINT fk_sync_attempt_record FOREIGN KEY (sync_record_id) REFERENCES sync.sync_record (id)
);

-- Index backing "attempts since last success/reset" and retention pruning
CREATE INDEX idx_sync_attempt_record_started_at ON sync.sync_attempt (sync_record_id, started_at DESC);

-- Comments for sync_attempt
COMMENT ON TABLE sync.sync_attempt IS 'Append-only history of synchronisation attempts (design.md D15)';
COMMENT ON COLUMN sync.sync_attempt.acting_user IS 'Opaque acting-user identifier for manually triggered attempts only (D15)';

-- ============================================================================
-- 39. SYNC_SCHEDULE TABLE
-- Scheduling state for one sync_record, split out from it (proposal.md
-- sync-followup-outcome-writer-transactions, task 2.3): dirty_since and
-- next_attempt_due_at are a scheduling hint only, never domain state, and must never
-- contend for the aggregate's optimistic lock. Deliberately no version column — a
-- concurrent markDirty write and an outcome-writer save must both be able to succeed
-- without racing each other.
--
-- Every sync_record gets its sync_schedule row at enrolment, so no read path has to
-- handle a missing one (see SyncScheduleRepositoryAdapter for the coded default used
-- when one is nonetheless absent).
-- ============================================================================

CREATE TABLE sync.sync_schedule
(
    sync_record_id      UUID      NOT NULL PRIMARY KEY,
    dirty_since          TIMESTAMP NULL,
    next_attempt_due_at  TIMESTAMP NULL,

    CONSTRAINT fk_sync_schedule_record FOREIGN KEY (sync_record_id) REFERENCES sync.sync_record (id)
);

COMMENT ON TABLE sync.sync_schedule IS 'Scheduling hint for one sync_record — never domain state, never versioned (design.md D9)';

-- Backs the due scan (design.md D10): one indexed lookup for dirty/retry-due records.
-- The only such index left (proposal.md task 4b.3 drops sync_record's own
-- idx_sync_record_due_scan/columns once findDueForScan's query moves onto this table).
CREATE INDEX idx_sync_schedule_due_scan ON sync.sync_schedule (dirty_since, next_attempt_due_at);

-- ============================================================================
-- NOTIFICATIONS.NOTIFICATION_DEVICE TABLE
-- Browser installations (push subscriptions) that receive web push notifications for a user.
-- Owned by the notifications module — common.users is not modified.
-- ============================================================================

CREATE TABLE notifications.notification_device
(
    id          UUID          NOT NULL PRIMARY KEY,
    user_id     UUID          NOT NULL REFERENCES common.users (id) ON DELETE CASCADE,
    endpoint    VARCHAR(1000) NOT NULL,
    p256dh      VARCHAR(1000) NOT NULL,
    auth        VARCHAR(1000) NOT NULL,
    description VARCHAR(200)  NOT NULL,
    enabled_at  TIMESTAMP     NOT NULL,

    -- Audit fields
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100)  NOT NULL,
    modified_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by VARCHAR(100)  NOT NULL,
    version     BIGINT        NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX idx_notification_device_endpoint ON notifications.notification_device (endpoint);
CREATE INDEX idx_notification_device_user ON notifications.notification_device (user_id);

COMMENT ON TABLE notifications.notification_device IS 'Browser installation (push subscription) receiving web push notifications for one user';
COMMENT ON COLUMN notifications.notification_device.endpoint IS 'Push service URL; unique across all devices';
COMMENT ON COLUMN notifications.notification_device.p256dh IS 'Client public key for payload encryption (encrypted at rest)';
COMMENT ON COLUMN notifications.notification_device.auth IS 'Client auth secret for payload encryption (encrypted at rest)';
COMMENT ON COLUMN notifications.notification_device.description IS 'Device label derived from the User-Agent at registration';

-- ============================================================================
-- NOTIFICATIONS.NOTIFICATION TABLE
-- One notification for one recipient (fan-out on write). All notification types share the table:
-- `type` discriminates the subtype, `attributes` holds the subtype's own attributes as JSON.
-- ============================================================================

CREATE TABLE notifications.notification
(
    id           UUID         NOT NULL PRIMARY KEY,
    recipient_id UUID         NOT NULL REFERENCES common.users (id) ON DELETE CASCADE,
    addressee_id UUID         NOT NULL REFERENCES common.users (id) ON DELETE CASCADE,
    type         VARCHAR(100) NOT NULL,
    attributes   TEXT         NOT NULL,
    occurred_at  TIMESTAMP    NOT NULL,
    read_at      TIMESTAMP,

    -- Audit fields
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   VARCHAR(100) NOT NULL,
    modified_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by  VARCHAR(100) NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_notification_recipient ON notifications.notification (recipient_id, occurred_at);
CREATE INDEX idx_notification_occurred_at ON notifications.notification (occurred_at);

COMMENT ON TABLE notifications.notification IS 'Notification shown in the feed of one recipient';
COMMENT ON COLUMN notifications.notification.addressee_id IS 'User the notification is about; differs from recipient_id in a guardian copy. Its settings decide delivery';
COMMENT ON COLUMN notifications.notification.type IS 'Notification type key; selects the subtype handler and the template directory';
COMMENT ON COLUMN notifications.notification.attributes IS 'JSON of the subtype-specific attributes (handler attributes DTO)';
COMMENT ON COLUMN notifications.notification.occurred_at IS 'When the notification was created; retention is counted from it';

-- ============================================================================
-- NOTIFICATIONS.NOTIFICATION_PREFERENCES TABLE
-- A user's changed channel settings per notification category. Only overrides are stored;
-- values not set here fall back to the defaults of the category.
-- ============================================================================

CREATE TABLE notifications.notification_preferences
(
    user_id     UUID         NOT NULL PRIMARY KEY REFERENCES common.users (id) ON DELETE CASCADE,
    overrides   TEXT         NOT NULL,

    -- Audit fields
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    modified_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by VARCHAR(100) NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0
);

COMMENT ON TABLE notifications.notification_preferences IS 'Channel settings a user (or a guardian) changed; identity is the user id';
COMMENT ON COLUMN notifications.notification_preferences.overrides IS 'JSON map of notification category key to {push, email}; null values mean use the category default';

-- ============================================================================
-- COMMON.SYSTEM_SETTING TABLE
-- Installation-wide settings stored as key/value pairs (for example the ORIS club key).
-- Each key declares in code whether its value is stored encrypted.
-- ============================================================================

CREATE TABLE common.system_setting
(
    setting_key   VARCHAR(100)  NOT NULL PRIMARY KEY,
    setting_value VARCHAR(2000) NOT NULL,
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE common.system_setting IS 'Installation-wide settings (key/value). Absence of a row means the setting is not set.';
COMMENT ON COLUMN common.system_setting.setting_key IS 'Well-known name of the setting, defined in code (for example oris.club-key)';
COMMENT ON COLUMN common.system_setting.setting_value IS 'Text form of the value; hex-encoded ciphertext for settings declared as encrypted';
COMMENT ON COLUMN common.system_setting.updated_at IS 'When the value was last written';

-- ============================================================================
-- BOOTSTRAP DATA NOTE
-- Bootstrap data (admin user and OAuth2 client) is managed by
-- BootstrapDataLoader component which reads credentials from environment variables.
-- This prevents credentials from being exposed in version control.
-- See: com.klabis.common.bootstrap.BootstrapDataLoader
-- ============================================================================
