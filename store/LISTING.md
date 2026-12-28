# Chrome Web Store listing

Copy each text into the field with the same name in the [developer dashboard](https://chrome.google.com/webstore/devconsole).

## Store listing

**Description**

```
Stuck on a LeetCode problem? HintCoach gives you a hint, not the answer.

HintCoach opens in a side panel next to the problem you are solving. It helps you think and leaves the solution to you.

THREE HINTS, ONE AT A TIME
1. A gentle nudge: what to notice in the problem.
2. The approach in plain English.
3. The pattern and its steps, in words.
You decide when to open the next hint. HintCoach does not show code or full solutions.

CHECK YOUR CODE
Load your code from the LeetCode editor or paste it. You get its time and space complexity, likely bugs, edge cases to test and questions to think about. The fix stays your job. Works with Java, C++, Python and JavaScript.

SEE YOUR PROGRESS
See which patterns you needed most help with and how often you practiced.

GOOD TO KNOW
- Free: 10 hints and 3 code checks per day.
- You need a free account (email and password).
- The hints are written by AI (Google Gemini) and can be wrong.
- The first request after a quiet time can take about a minute, because the server has to wake up.
- HintCoach does not work on contest pages, on purpose.
- For people who are 18 or older.

YOUR DATA
HintCoach reads a problem only while its panel is open, and only after you agree. It reads your code only when you click the button, and never saves it. You can delete your account and its data in the panel at any time.

HintCoach is an independent student project. It is not made, sponsored or approved by LeetCode.
```

**Category:** Education

**Language:** English

**Store icon:** `extension/public/icon/128.png`

**Screenshots:** `screenshot-1.png` to `screenshot-4.png` in this folder

**Small promo tile:** `promo-tile.png` in this folder

**Homepage URL:** `https://github.com/vanshkapil-dev/hintcoach`

**Support URL:** `https://github.com/vanshkapil-dev/hintcoach/issues`

## Privacy

**Single purpose**

```
HintCoach helps users solve the LeetCode problem they have open. It gives step-by-step hints and feedback on their own code in a side panel, without showing the solution.
```

**Justification for sidePanel**

```
The whole user interface is a side panel, so users can read hints next to the LeetCode problem.
```

**Justification for storage**

```
Stores the login token and the user's consent on the user's computer, so they do not have to sign in every time.
```

**Justification for scripting**

```
Used for two things on leetcode.com only: to read the user's own code from the LeetCode editor when they click "Load from LeetCode", and to load the content script in LeetCode tabs that were already open when the extension was installed.
```

**Justification for host permissions**

```
https://leetcode.com/* is needed to read the title, difficulty and text of the problem the user has open, so that the hints fit that problem.
https://hintcoach-api.onrender.com/* is our own server. It handles accounts, limits and progress and creates the hints.
```

**Are you using remote code?** No, I am not using remote code.

**Data usage:** tick these four.

- Personally identifiable information (the email address)
- Authentication information (the password)
- User activity (which hints were opened and when)
- Website content (the problem text, and the user's code when they ask for a check)

Then tick all three statements below the list.

**Privacy policy URL:** `https://github.com/vanshkapil-dev/hintcoach/blob/main/docs/privacy.md`

## Distribution

- **Payment:** free of charge
- **Visibility:** public
- **Regions:** do not select the European Economic Area, the United Kingdom or Switzerland. Google requires the paid Gemini tier for users there.

## Test instructions

```
No test account is needed. Any email address works, because there is no email verification.

1. Open https://leetcode.com/problems/two-sum/
2. Click the HintCoach icon in the toolbar. The side panel opens.
3. Tick "I am 18 or older" and click "I agree".
4. Click "New here? Create an account" and enter any email and a password with at least 8 characters.
5. Click "Get hint 1".

The server sleeps when nobody uses it. If the first request is slow, please wait about a minute and try again.
To test the code check: open the "Code check" tab, paste any code and click "Analyze my code".
To delete the account: open the "Progress" tab and click "Delete account".
```
