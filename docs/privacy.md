# HintCoach privacy policy

Last updated: 28 December 2026

HintCoach is a Chrome extension that gives hints for LeetCode problems. This page explains what happens to your data.

## Your consent

The first screen of the extension explains what we use and asks for your consent. Before you agree, HintCoach reads nothing and sends nothing. HintCoach is only for people who are 18 or older.

## What we store

- Your email address and a BCrypt hash of your password. We never store the password itself.
- Which problems you asked for help with, how many hint levels you opened, and when.
- How many hints and code checks you used each day.
- For each code check: the language, the time and space complexity, the number of issues and the date.
- For each problem: its LeetCode name, title, difficulty, a fingerprint (hash) of its text, and the hints we generated.

## What we never store

- The code you submit. It is used in memory for one check and then dropped.
- The text of LeetCode problems.
- Your LeetCode account, cookies, submissions or browsing history.

## When the extension reads a page

While the side panel is open next to a LeetCode problem, the extension reads that problem's title, difficulty, description, examples and constraints, and sends them to our server. It reads your code only when you click "Load from LeetCode", and sends it only when you click "Analyze my code". It cannot read any other website.

## Who else gets data

We send the problem text, and your code if you ask for a code check, to the **Google Gemini API** to create the answer. We do not send your email address or your user ID. On Gemini's free tier, Google may use this content to improve its products, and people may review it. Do not submit code that is confidential. See the [Gemini API terms](https://ai.google.dev/gemini-api/terms).

Our server runs on Render and our database on Neon. We do not sell data and we show no ads.

## Limited Use

HintCoach's use and transfer of user data follows the [Chrome Web Store User Data Policy](https://developer.chrome.com/docs/webstore/program-policies/limited-use), including the Limited Use requirements. We use the data only to give hints, check code, show your progress and enforce the daily limits. We never use it for ads, for credit decisions or for anything else, and we give it only to the services named above, because HintCoach cannot work without them.

## On your computer

The extension keeps your login token in Chrome's extension storage. It is deleted when you sign out or remove the extension.

## Your choices

You can delete your account in the extension: open the Progress tab and click "Delete account". This deletes your email address, password hash, progress, usage and code check history at once. Our database provider can keep a recovery copy for a few hours. The hints we generated stay, because all users share them and they contain nothing about you.

Questions? Open an issue on the [project's GitHub page](https://github.com/vanshkapil-dev/hintcoach/issues). Issues are public, so do not write personal data there.
