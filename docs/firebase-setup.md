---
layout: page
title: Firebase Setup Guide
permalink: /firebase-setup/
---

This guide describes how to configure Firebase Authentication and Cloud
Firestore for the Sylvara Android app.

## 1. Create a Firebase project

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name
   `com.personal.studytracker`.
3. The app currently uses Firebase Authentication and Cloud Firestore. Keep
   billing and usage limits in mind: quotas and pricing are controlled by
   Google and can change. A no-cost plan is not a promise of unlimited service
   or permanent free usage.

## 2. Add the Android configuration

Download `google-services.json` for the registered Android app and place it at
`android-app/google-services.json`. The Gradle build applies the Google
Services plugin when this file exists.

This file is ignored by the repository's Git configuration. Do not commit it or
share it publicly; use a Firebase project and configuration controlled by the
app owner. If the Firebase project or Android app registration changes,
download the matching configuration again.

## 3. Configure Authentication

In Firebase Console, open **Authentication → Sign-in method** and enable:

- **Email/Password** for email-based accounts.
- **Google** for Google sign-in.

For Google sign-in, register the SHA certificate fingerprints used by the
build in Firebase Project settings. Use the debug signing certificate for
local debug builds. For production, also configure the release signing
certificate and, if distributed through Google Play, the Play App Signing
certificate fingerprints shown in Play Console. Then download a fresh
`google-services.json`.

To see the fingerprints for locally configured build variants, run
`./gradlew signingReport` from the `android-app/` directory. Register the
appropriate SHA-1 and SHA-256 values in Firebase; do not assume the debug
fingerprint is the same as the release or Play App Signing fingerprint.

The app calls Firebase Authentication with the selected provider. A Firebase
Authentication user is created automatically when the first sign-in succeeds;
users do not need to be manually added in Firebase Console.

## 4. Create Firestore and set security rules

Create a Cloud Firestore database. Sylvara stores sync data at:

```text
users/{uid}/sync/state
```

Use rules that let a signed-in user read and write only under their own UID:

```text
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId}/sync/{document} {
      allow read, write: if request.auth != null
                         && request.auth.uid == userId;
    }
  }
}
```

Publish the rules in the Firebase Console. Do not use open rules such as
`allow read, write: if true`. Firestore rules are essential: the app's client
code is not a security boundary.

## 5. What sync stores

The app syncs a serialized tracker snapshot and topic-time credits. The tracker
can include habits and check-ins, plans, targets, study sessions, reading logs,
reviews, study comparisons, daily notes, job-application records, achievements,
and topics/checklist progress. The Firestore document also includes a format
version, an integrity hash, and an update timestamp.

The document belongs to the Firebase Authentication UID of the signed-in user.
Sync reads local and cloud state, merges tracker records, writes changes when
needed, and applies the merged state locally. Signing out does not delete the
local data or the Firestore document. See
[Account and Data Requests]({{ '/account-and-data/' | relative_url }}) for the
current deletion request process.

## 6. Verify setup

1. Install a debug build on a test device.
2. Create a test account or sign in with a test Google account.
3. Add a harmless test habit or study record and run **Sync now** from Settings.
4. Confirm the document is created only under that account's UID in Firestore.
5. Sign in on a second test device and confirm the record syncs.
6. Review Firestore rules and authentication provider settings if sign-in or
   sync fails.

Use test accounts and non-sensitive sample data during setup. Avoid connected
instrumentation tests on a personal device with important local app data:
Android test cleanup can reinstall the app and remove its local storage.

## Common setup problems

- **Google sign-in fails:** check that Google sign-in is enabled, the correct
  SHA fingerprints are registered, and a fresh `google-services.json` is in
  `android-app/`.
- **Email sign-in fails:** confirm Email/Password is enabled in Firebase
  Authentication and that the credentials are valid.
- **Firestore reports `PERMISSION_DENIED`:** publish the user-scoped rules
  above; confirm the app is signed in and that the JSON file points to the
  intended Firebase project.
- **Sync is unavailable:** check network access, Firestore availability, and
  project quotas.

## Production and account deletion

Before production distribution, configure and verify the production signing
certificate and Play App Signing fingerprints. Re-check the Firestore rules
after any project or app configuration change.

This version has no in-app account-deletion control. If a verified deletion
request is received, the project administrator must remove the Firebase
Authentication user and its `users/{uid}/sync/state` document. Removing the
Firebase Authentication user alone does not remove the Firestore document.
See the [account and data request page]({{ '/account-and-data/' | relative_url }})
for user-facing instructions.
