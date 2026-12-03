# Safe Secure AI

An Android personal-safety application built with Java and Firebase.

## Main modules
- User registration and login (Firebase Authentication)
- SOS assistance and safe-journey tracking
- Trusted contacts and guardian tracking
- Incident reporting and volunteer support
- Women Safety Toolkit
- Gemini-powered AI Safety Companion integration
- AI Surveillance / crowd-monitoring Android interface

## Tech stack
- Java, Android SDK, Android Studio
- Firebase Authentication and Cloud Firestore
- Firebase AI Logic
- Google Play Services Location

## Setup
1. Clone this repository and open the `Safe_SecureAI` project folder in Android Studio.
2. Create/configure a Firebase project.
3. Download your own `google-services.json` from Firebase Console and place it at `app/google-services.json`. This file is intentionally excluded from this public repository.
4. Enable Firebase Authentication and Cloud Firestore.
5. Sync Gradle and run the app on an Android device.

## AI backend
The Android source includes the AI surveillance client and screens. The separate Python computer-vision backend is not included in the supplied archive. Configure the backend base URL for your own development environment before using live surveillance. Do not commit private LAN addresses, credentials, or API keys.

## Security
Never commit Firebase service-account credentials, private API keys, signing keystores, `local.properties`, or real user data. Restrict Firebase API keys and configure Firebase Security Rules before deployment.

## Project status
This repository contains the Android project source and resources supplied in the project archive. Features requiring external Firebase configuration or the separate AI backend must be configured independently.
