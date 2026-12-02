---
layout: page
title: Account and Data Requests
permalink: /account-and-data/
---

## Sign-in and account creation

Sylvara supports email/password and Google sign-in through Firebase
Authentication. Firebase creates the app's Firebase Authentication user when
the first sign-in with a provider succeeds. This creates an app authentication
record; it does not create, change, or delete the underlying Google account.

## Signing out

Signing out disconnects the current Firebase sign-in in Sylvara. It does not
delete the Firebase account, the Firestore sync record, or the tracker stored
locally on the phone.

## Request cloud account deletion

This app version does not yet include an in-app account-deletion control. To
request deletion of your Firebase Authentication account and its Sylvara
Firestore sync record:

1. Email [all4.nar2@gmail.com](mailto:all4.nar2@gmail.com) from the address
   associated with your sign-in.
2. Use **Sylvara account deletion** as the subject and identify whether you
   signed in with Google or email/password. Do not email your password.
3. We may ask you to verify account ownership before processing the request.

After verification, the Firebase project administrator must delete the
Firebase Authentication user and the matching Firestore document at
`users/{userId}/sync/state`. The request does not delete the tracker stored on
your phone. Remove Sylvara's local app data separately if you also want the
on-device copy removed.

Do not treat the current app as providing in-app self-service deletion: that
feature has not been implemented. If the account is still signed in on a
device, avoid syncing after a deletion request has been completed.
