# Keystore, Google Play Console API, and CI/CD Setup Guide

This guide documents the step-by-step setup process for signing the **MazeMob** Android App Bundle, setting up the automated publishing pipeline with GitHub Actions, and resolving common errors/issues encountered along the way.

---

## Table of Contents
1. [Generating the Keystore in Android Studio](#1-generating-the-keystore-in-android-studio)
2. [Preparing the Keystore for GitHub Actions (Base64 Encoding)](#2-preparing-the-keystore-for-github-actions-base64-encoding)
3. [Configuring Google Play Console API Access](#3-configuring-google-play-console-api-access)
4. [Fixing "Service Account Key Creation is Disabled" in Google Cloud](#4-fixing-service-account-key-creation-is-disabled-in-google-cloud)
5. [GitHub Actions Workflow Configuration](#5-github-actions-workflow-configuration)

---

## 1. Generating the Keystore in Android Studio

To distribute an app on the Google Play Store, it must be signed with a secure release key (Keystore).

### Steps
1. In Android Studio, go to **Build** > **Generate Signed Bundle / APK...**.
2. Select **Android App Bundle** and click **Next**.
3. Under **Key store path**, click **Create new...**.
4. Fill in the path where the keystore will be saved, define secure passwords, create a key alias, and fill out the basic certificate fields. Click **OK**.

### ⚠️ Issue Encountered: Keystore Saved Without File Extension
If you input a path like `C:\Users\Akelo\mazemob` without explicitly adding `.jks` or `.keystore` at the end, Android Studio creates the file without a file extension. 

* **Symptoms:** The file is not recognized as a keystore and looks like a generic system file in Windows Explorer.
* **Resolution:** You can still reference the file directly using its absolute path with no extension: `C:\Users\Akelo\mazemob`.

---

## 2. Preparing the Keystore for GitHub Actions (Base64 Encoding)

Because GitHub Secrets only accept text strings, you must convert the binary keystore file into a Base64-encoded text block.

### Steps
1. Open a **PowerShell** terminal on your Windows machine.
2. Run the following command (pointing to your exact key path):
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\Users\Akelo\mazemob")) | Out-File -FilePath C:\Users\Akelo\keystore_base64.txt
   ```
3. Open `C:\Users\Akelo\keystore_base64.txt` in a text editor (like Notepad), copy the entire string, and add it to your GitHub Repository Secrets as:
   * **Secret Name:** `PLAY_STORE_KEYSTORE_BASE64`

---

## 3. Configuring Google Play Console API Access

To allow GitHub Actions to push releases to the Play Store, you must link it to a Google Cloud Service Account.

### ⚠️ Issue Encountered: Cannot Locate the "API Access" Menu
Google Play Console separates account-level settings and app-level settings. The "API Access" configuration resides under the app-specific "Setup" section.

* **Resolution:**
  1. Click **Home** in the left menu.
  2. Select your app (**MazeMob**).
  3. Hover over the left navigation bar and **scroll down** to the very bottom.
  4. Expand the **Setup** section and select **API access**.

---

## 4. Fixing "Service Account Key Creation is Disabled" in Google Cloud

When trying to download the Service Account key (JSON format) from the Google Cloud Console, you might get blocked by a security policy.

```text
Service account key creation is disabled: 
An Organization Policy that blocks service accounts key creation has been enforced.
ID: iam.disableServiceAccountKeyCreation
```

### ⚠️ Issue Encountered: "Edit Policy" is Grayed Out
By default, standard Project Owners do not have permissions to modify Organization Policies. You must grant yourself the **Organization Policy Administrator** role at the parent folder/organization level.

### Resolution Steps
1. **Switch to Organization Scope:**
   * At the top of the Google Cloud Console, click the **Project Selector Dropdown** (next to the logo, showing "MazeMob").
   * Select your **Organization** node (which usually displays your domain name or "No Organization") instead of the "MazeMob" project.
2. **Grant the Admin Role:**
   * Go to **IAM & Admin** > **IAM**.
   * Find your email address and click the **Pencil icon** (Edit principal).
   * Click **Add another role** and assign yourself: **Organization Policy Administrator** (`roles/orgpolicy.policyAdmin`). Click **Save**.
3. **Edit and Disable the Constraint:**
   * Switch the top Project Selector back to **"MazeMob"**.
   * Go to **IAM & Admin** > **Organization policies**.
   * Search for the active constraint: **`Disable service account key creation`** (ID: `iam.disableServiceAccountKeyCreation`).
   * Click the three dots under Actions, and click **Edit policy**.
   * Select **Override parent's policy**.
   * Click **Add a rule**, and set its **Enforcement** to **Off**.
   * Click **Set policy** (Save).
4. Wait 1-2 minutes for the changes to propagate, then go back to the Service Account page and create your JSON key successfully.

---

## 5. GitHub Actions Workflow Configuration

Store the downloaded JSON key inside your GitHub repository secrets as `PLAY_STORE_JSON_KEY`. Here is the automated workflow file that uses these values:

```yaml
name: Deploy to Google Play

on:
  push:
    branches:
      - main

jobs:
  deploy:
    runs-on: ubuntu-latest

    steps:
      - name: Checkout Code
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'zulu'
          java-version: '17'
          cache: 'gradle'

      - name: Grant Execute Permission for Gradlew
        run: chmod +x gradlew

      - name: Decode Keystore
        run: |
          echo "${{ secrets.PLAY_STORE_KEYSTORE_BASE64 }}" | base64 --decode > app/release-keystore.jks

      - name: Build Signed Release Bundle
        run: |
          ./gradlew bundleRelease \
            -Pandroid.injected.signing.store.file=release-keystore.jks \
            -Pandroid.injected.signing.store.password=${{ secrets.PLAY_STORE_KEYSTORE_PASSWORD }} \
            -Pandroid.injected.signing.key.alias=${{ secrets.PLAY_STORE_KEY_ALIAS }} \
            -Pandroid.injected.signing.key.password=${{ secrets.PLAY_STORE_KEY_PASSWORD }}

      - name: Upload to Google Play
        uses: r0adkll/upload-google-play@v1
        with:
          serviceAccountJsonPlainText: ${{ secrets.PLAY_STORE_JSON_KEY }}
          packageName: com.shaulakelo.mazemob
          releaseFiles: app/build/outputs/bundle/release/app-release.aab
          track: internal
          status: completed
```
