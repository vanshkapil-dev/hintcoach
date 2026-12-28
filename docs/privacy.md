# HintCoach privacy policy

Last updated: 28 December 2026

HintCoach is a Chrome extension that gives hints for LeetCode problems. This page explains what happens to your data.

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

## On your computer

The extension keeps your login token in Chrome's extension storage. It is deleted when you sign out or remove the extension.

## Your choices

To have your account and its data deleted, open an issue on the project's GitHub page. Do not put your password in it.
