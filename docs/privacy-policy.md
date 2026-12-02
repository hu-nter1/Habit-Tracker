---
layout: page
title: Privacy Policy
permalink: /privacy-policy/
---

**Effective date: December 2, 2026**

This Privacy Policy explains how Sylvara for Android handles information when
you use the app. “Sylvara,” “we,” or “the app” refers to the Sylvara Android
application and its operator. Questions can be sent to
[all4.nar2@gmail.com](mailto:all4.nar2@gmail.com).

## Information Sylvara handles

### Information you enter

Sylvara stores the tracker information you create, which may include:

- Habits and dated check-ins.
- Plans, goals, and target entries.
- Focus sessions, reading logs, durations, page counts, and notes.
- Reviews, study comparisons, and daily notes.
- Topic names, curriculum steps, completion status, and topic-time credits.
- Achievements and job-application details, including company, role, status,
  dates, and notes.

Some of this information can be personal or sensitive depending on what you
choose to enter. Avoid entering information you do not want stored on your
device or, when sync is enabled, in your Firebase project.

### Account information

You may sign in using email/password or Google through Firebase Authentication.
Firebase processes the authentication information needed to create and maintain
your sign-in, including your Firebase user identifier and the provider
information associated with the method you choose. Google sign-in is used to
authenticate you; Sylvara does not request access to Gmail or Google Drive.

### Local and sync information

Tracker information is stored in the app's private storage on your device.
Optional Firebase sync stores a serialized tracker snapshot and topic-time
credits in Cloud Firestore under your Firebase user ID. The sync record also
contains a format version, an integrity hash, and a server update timestamp.
The tracker snapshot may include the information listed above.

App preferences for timers, reminders, and other device behavior are stored
locally and are not part of the tracker snapshot sent by the sync feature.
Sylvara may keep local tracker backups in its private app storage.

## How information is used

Information is used to provide the app's tracker features, restore and display
your progress, synchronize progress between devices when you sign in and sync,
and troubleshoot support requests you choose to send us.

## Services and sharing

When you use sign-in or cloud sync, information is processed by Google Firebase
Authentication and Cloud Firestore in the Firebase project configured for
Sylvara. Google's processing is also subject to
[Google's Privacy Policy](https://policies.google.com/privacy) and the terms
applicable to Firebase. Sylvara does not sell your tracker information and this
version does not include advertising or analytics SDKs.

We do not send tracker information to other users. Your Firestore sync record
is scoped to your Firebase user ID by the project's security rules. The project
operator may access project data for support and administration.

## Retention and deletion

Signing out does not delete the tracker stored on your device or the cloud sync
record. The app does not automatically expire or delete the cloud sync record.
Local data is held in app-private storage; clearing Sylvara's app storage or
uninstalling it removes that local copy. Android device behavior and any copies
you make outside the app are outside Sylvara's control.

This version does not provide an in-app account-deletion control. To ask for
deletion of the Firebase account and its Sylvara cloud sync record, email
[all4.nar2@gmail.com](mailto:all4.nar2@gmail.com) from the address associated
with the account and include “Sylvara account deletion” in the subject. We may
ask for information needed to verify that you control the account. A verified
request must be handled by the Firebase project administrator, who can remove
the Firebase Authentication user and the associated Firestore document at
`users/{userId}/sync/state`. Deleting cloud data does not delete the local
tracker on your device; remove local app data separately if you want to do so.

## Security

Cloud access is controlled by Firebase Authentication and Firestore security
rules. The app is designed to restrict each sync record to the signed-in user's
Firebase ID. Keep your Google account and device secure. No app or network
service can guarantee absolute security.

## Changes and contact

We may update this Policy when the app or its data practices change. The latest
version and its effective date will be published on this page. Contact
[all4.nar2@gmail.com](mailto:all4.nar2@gmail.com) with privacy questions or
requests.
