# Upload TUXlarped to GitHub from Termux

No PC and no GitHub connection to ChatGPT are needed. You control the GitHub account and repository.

## 1. Prepare Termux

Install Termux from F-Droid or its official GitHub release. Open it and run:

```sh
pkg update -y
pkg install git openssh -y
termux-setup-storage
```

Allow storage access when Android asks.

## 2. Extract the ZIP

Download `TUXlarped-runtime-bundle.zip` to your phone's Download folder. Then:

```sh
cd ~/storage/downloads
unzip TUXlarped-runtime-bundle.zip
cd TUXlarped-runtime-bundle
```

If the ZIP extracts into a differently named folder, `cd` into that folder.

## 3. Configure Git identity

Use the name/email associated with your GitHub commits:

```sh
git config --global user.name "YOUR_GITHUB_USERNAME"
git config --global user.email "YOUR_GITHUB_EMAIL"
```

## 4. Create an empty GitHub repository

In the GitHub mobile website, create a new repository named `TUXlarped`. For the easiest first push, do not initialize it with a README, license or .gitignore if this local folder already contains those files.

Copy the repository HTTPS URL, for example:
`https://github.com/YOUR_USERNAME/TUXlarped.git`

## 5. Commit and push

Run these commands from the extracted project root:

```sh
git init
git add .
git status
git commit -m "Import TUXlarped runtime workspace"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/TUXlarped.git
git push -u origin main
```

Replace the example URL with your actual repository URL.

GitHub may ask for authentication. For HTTPS Git operations, use a GitHub Personal Access Token as the password (not your normal GitHub account password), or configure SSH. Create a token with the minimum repository permissions needed. Enter it only into Termux's password prompt; it will not be displayed. Never put it in a command, source file, screenshot, or chat.

## If `remote origin already exists`

```sh
git remote set-url origin https://github.com/YOUR_USERNAME/TUXlarped.git
git push -u origin main
```

## If the GitHub repository is not empty

If you created it with a README/license, the first push may be rejected because histories differ. Safest for beginners: create a new empty repository, or stop and ask before using `git pull --rebase`.

## Updating after future changes

After replacing the project files with a newer bundle:

```sh
git add .
git commit -m "Update TUX Runtime"
git push
```

Do not delete `.git` when updating an existing local clone.
