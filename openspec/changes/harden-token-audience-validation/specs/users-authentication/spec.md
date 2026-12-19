# Spec Delta

## ADDED Requirements

### Requirement: Permission Scopes

Every permission SHALL belong to exactly one Klabis scope, named by the area of the permission (e.g. members, events, tags). The set of Klabis scopes SHALL be exactly the set of these areas.

#### Scenario: New permission area has a scope

- **WHEN** a permission from any area (e.g. tag assignment or notification settings) exists
- **THEN** a Klabis scope for that area exists and can be registered for a client

### Requirement: Frontend Scope

The system SHALL provide a frontend scope for the Klabis web application. A token granted the frontend scope SHALL grant all Klabis scopes; the frontend scope itself SHALL NOT appear in the access token.

#### Scenario: Member uses all areas of the Klabis application

- **WHEN** a member signs in to the Klabis web application
- **THEN** the member can use every area of the application (members, events, groups, finance, ...) according to their permissions
- **AND** no area is refused because a scope was not requested

### Requirement: Access Token Audience for API Access

The system SHALL accept an access token for API access only when it was issued for the Klabis API. An access token SHALL be issued for the Klabis API exactly when at least one Klabis scope was granted to it (including via the frontend scope); a client can be granted only scopes it is registered for.

#### Scenario: Access token issued to a client without Klabis scopes is rejected by the API

- **GIVEN** a user signed in to the monitoring Grafana through single sign-on
- **WHEN** the access token issued to Grafana is used to call the Klabis API
- **THEN** the request is rejected as unauthenticated
- **AND** no data is returned

#### Scenario: Client cannot obtain API access by requesting an unregistered scope

- **WHEN** a client requests a Klabis scope or the frontend scope it is not registered for
- **THEN** the authorization request is rejected
- **AND** no access token for the Klabis API is issued

#### Scenario: Other clients can still sign users in

- **WHEN** a user signs in to the monitoring Grafana through single sign-on
- **THEN** the sign-in succeeds and Grafana receives the user's profile via UserInfo

### Requirement: Machine Client Permissions by Scope

An access token issued to a machine client without a user SHALL carry every permission of each granted Klabis scope that can be held over the whole area. Permissions that can be held only for specific members, events or groups SHALL NOT be carried, since there is no user.

#### Scenario: Machine client granted the events scope

- **WHEN** a machine client obtains a token with the events scope
- **THEN** it can perform every events operation available over all events
- **AND** it does not get permissions granted only for specific events (e.g. editing one event as its organizer)
- **AND** it cannot perform operations of areas whose scope it was not granted
