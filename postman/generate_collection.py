"""Generate the importable Postman collection for the implemented API."""

import json
from pathlib import Path


BASE = "{{baseUrl}}/api/v1"
ORG = BASE + "/organizations/{{organizationId}}"


def script(kind, lines):
    return {"listen": kind, "script": {"type": "text/javascript", "exec": lines.splitlines()}}


def request(name, method, path, *, body=None, public=False, description="", capture=None, pre=None):
    prefix = "{{baseUrl}}/"
    if not path.startswith(prefix):
        raise ValueError(f"Unexpected request URL: {path}")
    route_parts = path[len(prefix):].split("/")
    req = {
        "name": name,
        "request": {
            "method": method,
            "header": [{"key": "Content-Type", "value": "application/json"}] if body is not None else [],
            "url": {"raw": path, "host": ["{{baseUrl}}"], "path": route_parts},
            "description": description,
        },
        "response": [],
    }
    if body is not None:
        req["request"]["body"] = {"mode": "raw", "raw": json.dumps(body, indent=2), "options": {"raw": {"language": "json"}}}
    if public:
        req["request"]["auth"] = {"type": "noauth"}
    events = []
    if pre:
        events.append(script("prerequest", pre))
    if capture:
        events.append(script("test", capture))
    if events:
        req["event"] = events
    return req


def folder(name, description, items):
    return {"name": name, "description": description, "item": items}


capture_id = lambda variable: f"if (pm.response.code === 201) {{ pm.collectionVariables.set('{variable}', pm.response.json().id); }}"

organization_body = {
    "name": "{{organizationName}}",
    "slug": "{{organizationSlug}}",
    "timezone": "{{organizationTimezone}}",
    "owner": {
        "email": "{{ownerEmail}}",
        "password": "{{password}}",
        "displayName": "AURA Owner",
    },
}
trainer_body = {"email": "{{trainerEmail}}", "password": "{{password}}", "displayName": "AURA Trainer", "role": "TRAINER"}
client_body = {"email": "{{clientEmail}}", "password": "{{password}}", "displayName": "AURA Client", "role": "CLIENT"}
additional_owner_body = {"email": "{{additionalOwnerEmail}}", "password": "{{password}}", "displayName": "Second Owner", "role": "OWNER"}
plan_body = {"name": "Monthly Coaching", "durationDays": 30, "price": 999.00, "features": "Coaching access"}

today_in_org_timezone = """const zone = pm.collectionVariables.get('organizationTimezone') || 'UTC';
const parts = new Intl.DateTimeFormat('en-US', {timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit'}).formatToParts(new Date());
const value = Object.fromEntries(parts.map(part => [part.type, part.value]));
pm.collectionVariables.set('membershipStartDate', `${value.year}-${value.month}-${value.day}`);"""

collection = {
    "info": {
        "name": "AURA Fitness API — Through Phase 1",
        "description": "All implemented endpoints. Run Register Organization, Login as Owner, Create Trainer, Create Client, then the profile and coaching requests. Collection variables capture IDs and the bearer token. Run requests individually: status changes, ending, archiving, cancellation, and expiration alter later examples. Change organizationSlug before registering again. Membership payment status is a manual record, not a payment charge.",
        "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json",
    },
    "auth": {"type": "bearer", "bearer": [{"key": "token", "value": "{{accessToken}}", "type": "string"}]},
    "variable": [
        {"key": "baseUrl", "value": "http://localhost:8000", "type": "string"},
        {"key": "organizationName", "value": "AURA Fitness Demo", "type": "string"},
        {"key": "organizationSlug", "value": "aura-fitness-demo", "type": "string"},
        {"key": "organizationTimezone", "value": "Asia/Kolkata", "type": "string"},
        {"key": "ownerEmail", "value": "owner@example.com", "type": "string"},
        {"key": "additionalOwnerEmail", "value": "second-owner@example.com", "type": "string"},
        {"key": "trainerEmail", "value": "trainer@example.com", "type": "string"},
        {"key": "clientEmail", "value": "client@example.com", "type": "string"},
        {"key": "password", "value": "secure-password", "type": "string"},
        *({"key": key, "value": "", "type": "string"} for key in (
            "organizationId", "accessToken", "trainerId", "clientId", "assignmentId", "planId", "membershipId", "membershipStartDate"
        )),
    ],
    "item": [
        folder("Health", "Public application health check.", [
            request("Health", "GET", "{{baseUrl}}/health", public=True),
        ]),
        folder("Organizations and Authentication", "Registration and login are public; organization retrieval requires a token.", [
            request("Register Organization and First Owner", "POST", BASE + "/organizations", body=organization_body, public=True,
                    description="Creates the organization and its first owner atomically. Use a new slug for each run.", capture=capture_id("organizationId")),
            request("Login as Owner", "POST", BASE + "/auth/login",
                    body={"organizationSlug": "{{organizationSlug}}", "email": "{{ownerEmail}}", "password": "{{password}}"}, public=True,
                    capture="if (pm.response.code === 200) { pm.collectionVariables.set('accessToken', pm.response.json().accessToken); }"),
            request("Get Organization", "GET", ORG, description="Any active member of this organization."),
        ]),
        folder("Users", "Owner manages users. A user can retrieve their own account.", [
            request("Create Trainer User", "POST", ORG + "/users", body=trainer_body, capture=capture_id("trainerId"), description="Owner only."),
            request("Create Client User", "POST", ORG + "/users", body=client_body, capture=capture_id("clientId"), description="Owner only. Same endpoint as Create Trainer User, with CLIENT role."),
            request("Create Additional Owner User", "POST", ORG + "/users", body=additional_owner_body,
                    description="Owner only. Same endpoint as Create Trainer User, with OWNER role."),
            request("List Users", "GET", ORG + "/users", description="Owner only."),
            request("Get User", "GET", ORG + "/users/{{trainerId}}", description="Owner or the requested user. Change trainerId to another user ID as needed."),
            request("Change User Status", "PATCH", ORG + "/users/{{trainerId}}/status",
                    body={"status": "SUSPENDED"}, description="Owner only; another user's status may be ACTIVE or SUSPENDED. Suspended tokens stop working."),
        ]),
        folder("Profiles", "Create the matching profile before assigning or enrolling a user.", [
            request("Create Trainer Profile", "POST", ORG + "/users/{{trainerId}}/trainer-profile",
                    body={"certification": "NASM", "bio": "Strength coach", "capacity": 12}, description="Owner or that trainer."),
            request("Get Trainer Profile", "GET", ORG + "/users/{{trainerId}}/trainer-profile", description="Owner or that trainer."),
            request("Create Client Profile", "POST", ORG + "/users/{{clientId}}/client-profile",
                    body={"dateOfBirth": "1998-04-12", "goals": "Build strength", "emergencyContact": "Family"}, description="Owner or that client."),
            request("Get Client Profile", "GET", ORG + "/users/{{clientId}}/client-profile", description="Owner or that client."),
        ]),
        folder("Trainer–Client Assignments", "One active trainer per client. Trainer capacity is enforced.", [
            request("Create Assignment", "POST", ORG + "/assignments",
                    body={"trainerId": "{{trainerId}}", "clientId": "{{clientId}}"}, capture=capture_id("assignmentId"), description="Owner only."),
            request("List Assignments", "GET", ORG + "/assignments", description="Owner sees all; trainer or client sees their own."),
            request("Get Assignment", "GET", ORG + "/assignments/{{assignmentId}}", description="Owner or involved trainer/client."),
            request("End Assignment", "PATCH", ORG + "/assignments/{{assignmentId}}/end", description="Owner only. Active assignments only."),
        ]),
        folder("Membership Plans", "Plans can be archived; archived plans stay readable but cannot receive new enrollments.", [
            request("Create Membership Plan", "POST", ORG + "/membership-plans", body=plan_body, capture=capture_id("planId"), description="Owner only."),
            request("List Membership Plans", "GET", ORG + "/membership-plans", description="Any active organization member."),
            request("Get Membership Plan", "GET", ORG + "/membership-plans/{{planId}}", description="Any active organization member."),
            request("Update Membership Plan", "PUT", ORG + "/membership-plans/{{planId}}",
                    body={"name": "Monthly Coaching Plus", "durationDays": 30, "price": 1099.00, "features": "Coaching access and check-ins"}, description="Owner only; active plans only."),
            request("Archive Membership Plan", "PATCH", ORG + "/membership-plans/{{planId}}/archive", description="Owner only. Run after enrollment."),
        ]),
        folder("Memberships", "The owner records payment manually. Activation requires PAID status and today's date within the membership period.", [
            request("Enroll Client", "POST", ORG + "/memberships",
                    body={"clientId": "{{clientId}}", "planId": "{{planId}}", "startsOn": "{{membershipStartDate}}"},
                    pre=today_in_org_timezone, capture=capture_id("membershipId"), description="Owner only. Pre-request script sets startsOn to today in the organization's timezone."),
            request("List Memberships", "GET", ORG + "/memberships", description="Owner sees all; client sees their own."),
            request("Get Membership", "GET", ORG + "/memberships/{{membershipId}}", description="Owner or enrolled client."),
            request("Record Payment Status", "PATCH", ORG + "/memberships/{{membershipId}}/payment-status",
                    body={"paymentStatus": "PAID"}, description="Owner only. Manual transitions: PENDING → PAID or FAILED; FAILED → PAID; PAID → REFUNDED. Refunding cancels membership."),
            request("Activate Membership", "PATCH", ORG + "/memberships/{{membershipId}}/activate", description="Owner only. Run after recording PAID payment status."),
            request("Cancel Membership", "PATCH", ORG + "/memberships/{{membershipId}}/cancel", description="Owner only. Pending or active memberships."),
            request("Expire Membership", "PATCH", ORG + "/memberships/{{membershipId}}/expire", description="Owner only. Only after endsOn; no automatic expiration job yet."),
        ]),
    ],
}

output = Path(__file__).with_name("AURA-Fitness.postman_collection.json")
output.write_text(json.dumps(collection, indent=2) + "\n", encoding="utf-8")
print(output)
