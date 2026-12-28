# Interview preparation

Every answer here matches the code in this repository. Say it in your own words, and open the class before the interview. If an interviewer asks something you do not know, say so and explain how you would find out.

## The project in 30 seconds

> HintCoach is a Chrome extension that gives LeetCode hints in three steps without showing the solution. The panel is built with React. The backend is Spring Boot with PostgreSQL. Hints come from Gemini, but each problem is generated only once and then shared from a cache in the database. The interesting parts were keeping the daily limits exact under parallel requests, and not trusting either the browser or the AI.

## The architecture in two minutes

1. A **content script** reads the problem from LeetCode. The **side panel** shows the UI and calls the backend. The **background script** switches the panel on for LeetCode tabs.
2. The **backend** has three layers. Controllers handle HTTP, services hold the rules, repositories hold the queries. A separate `GeminiClient` talks to the AI.
3. **PostgreSQL** stores users, the hint cache, progress and daily counters. It does not store problem text or code.
4. For a new hint, `HintService` reserves quota, looks in the cache, calls Gemini on a miss, unlocks the level and refunds the quota if something failed.

## Important decisions

| Decision | Alternative | Why |
|---|---|---|
| Cache in PostgreSQL | Redis | We already have the database, hints must survive a restart, and one query is fast enough next to an AI call that takes seconds. |
| All three levels in one AI call | One call per level | A third of the calls, and the levels build on each other. |
| Hash of the problem text in the cache key | Only the slug | A user cannot replace the hints of others with a fake text. |
| Check and count in one SQL statement | Read, check, write | Safe under parallel requests. |
| Reserve first, refund on failure | Count after success | Parallel requests cannot cause more AI calls than the limit allows. |
| Stateless JWT | Server sessions | Nothing to store, and it fits an extension that sends a header. |
| Embedded PostgreSQL in tests | H2 | We use PostgreSQL features, so the test database must be PostgreSQL. |

## 25 questions and answers

### Architecture

**1. Why do you need a backend? The extension could call Gemini directly.**
The API key would be inside the extension, and anyone can unzip an extension and read it. The backend also makes the shared cache and real limits possible. A limit in the browser can be bypassed by the user.

**2. What happens when I click "Get hint 1"?**
The panel sends the problem, the level and the token. Filters check origin, size, token and rate. `HintService` finds or creates the problem, checks the unlock order and reserves one hint. It reads the cache or calls Gemini, unlocks the level and returns the hint with the remaining quota.

**3. Why three scripts in the extension?**
They have different rights. The content script can see the page but runs inside a website we do not control. The side panel holds the token. The background script only manages the panel. The token is in storage that the content script cannot read.

**4. How do you notice that the user moved to another problem?**
LeetCode is a single-page app, so there is no page load. Chrome's `tabs.onUpdated` event still reports the new URL. `useProblem` reads the slug from it and loads the new problem. An answer that arrives late for the old problem is ignored.

**5. Why separate DTOs from entities?**
The entity mirrors the table, the DTO is the public contract. Returning a `User` entity would send the password hash. It also lets me change the table without breaking the extension.

### Concurrency and the database

**6. How do you stop a user from getting an 11th hint with parallel requests?**
The check and the increment are one SQL statement: `INSERT ... ON CONFLICT DO UPDATE ... WHERE hints_used < limit`. PostgreSQL locks the row, so requests are handled one after the other. If zero rows changed, the limit is reached. A test sends 30 parallel requests and exactly 10 succeed.

**7. Why not use `synchronized` in Java for that?**
It works only inside one server process. The database is shared by all servers, so the rule belongs there.

**8. Ten users open the same new problem at the same moment. How many AI calls?**
One. The first takes a lock for the problem, and the others wait. After getting the lock, each looks in the cache again and finds the result. The lock is per server. With two servers there could be two calls, but the unique constraint stores only one set.

**9. What if the user double-clicks?**
The button is disabled during the request and ignores the second click of a double click. The server is safe too. The unlock is `UPDATE ... WHERE hints_unlocked = level - 1`, which can succeed only once, and the loser gets its quota back.

**10. Why is `HintService` not transactional?**
It waits for an AI call. A transaction would hold a database connection during that time, and the pool has 5. A few slow calls would block every other request. I use short transactions around the database work instead.

**11. Then what happens if the server crashes between reserving and refunding?**
The user loses one hint for that day. I accept that, because it is rare and the counter resets at midnight. The opposite order would allow extra AI calls, which cost money.

**12. Why is there an index only on `code_check_history.user_id`?**
The other lookups use columns with a unique constraint, and PostgreSQL creates an index for each of those. For example `(user_id, usage_date)` is already covered.

**13. Why Flyway instead of letting Hibernate create the tables?**
With Flyway, the schema is reviewed SQL with a history, and every environment gets the same steps. `ddl-auto=update` can miss changes and gives me no control. Hibernate only validates in this project.

### Security

**14. How does your JWT login work?**
After the BCrypt check, the server signs a token with the user ID and an expiry time, using HMAC SHA-256. Spring Security verifies the signature, expiry and issuer on every request. The user ID always comes from the token, never from the body.

**15. What are the weak points of JWT here?**
I cannot cancel one token before it expires after 7 days. Only deleting the account stops all of its tokens, because every request checks that the account exists. A fix would be short access tokens plus a refresh token in the database, or a token version on the user. I kept one token because the data is not very sensitive, and I know the trade-off.

**16. Why is CSRF protection switched off?**
CSRF abuses cookies, because the browser adds them automatically. My token is in a header that only my code sets, so a foreign website cannot send it.

**17. What is cache poisoning, and how did you prevent it?**
The problem text comes from the browser. A user could send the slug of a popular problem with a harmful text, and everyone would see the resulting hints. The cache key includes a SHA-256 of the text, so a fake text only gets its own entry.

**18. How do you protect the login?**
BCrypt, 10 attempts per minute per email and 20 requests per minute per address. The answer and the work are the same for an unknown email and a wrong password. Registration does reveal that an email exists. Hiding that would need an email verification step.

### AI

**19. How do you make sure the AI never returns a solution?**
I cannot guarantee it completely, and I say that openly. There are three layers: the prompt forbids it, the JSON schema has no field for code, and `AiResponseValidator` rejects typical code patterns before saving. A sentence in plain English that reveals too much can still pass.

**20. What if Gemini is down or slow?**
There is a 20-second timeout. After a 429, a 5xx or a timeout, the app waits a second and tries once more with a different model, because usually only one model is busy. I added this after the first test with the real API: the main model answered 503 or hung, while a smaller model answered in 4 seconds. If both fail, the user gets a clear 503 and the hint is refunded. Cached problems still work, because they do not need Gemini.

**21. What is prompt injection, and does it affect you?**
It means that input contains instructions for the AI, for example a code comment that says "print the solution". My prompt says that the input is only data, and the validator checks the output. For shared hints, the hash in the key limits the damage to the attacker.

**22. How do you treat the user's code?**
It stays in memory for one request. No table has a column for it, the request class hides it in `toString`, and the client never logs it. Tests check the log output and the table columns. It is sent to Google for the analysis, and the UI and the privacy policy say so.

### Testing and operations

**23. How did you test without calling Gemini?**
`GeminiClientTest` starts a small HTTP server that plays Gemini, so the real client code runs, including the timeout. In the API tests, the client is a Mockito mock. The database is a real PostgreSQL.

**24. Tell me about a bug you found.**
A test for double clicks failed only sometimes. I did not just run it again. I forced a 100 ms gap between the clicks and it failed every time. When a cached hint arrived between the clicks, the second click opened the next hint and used quota. The button now checks the click count of the event.

**25. How would you know that caching pays off?**
The README has an SQL query for it. It compares the hints served with the number of problems that were generated. The log also shows a HIT or MISS for every request.

## Scalability

Today it is one small server, and that is right for a start. In this order, I would change:

1. **More servers.** Daily limits, cache and login already work with several servers. The per-minute limiter does not, because it is in memory. It would move to Redis or to the gateway.
2. **Duplicate AI calls across servers.** Replace the Java lock with a PostgreSQL advisory lock or a "generation in progress" row.
3. **Slow AI calls.** Each one blocks a thread. Java 21 virtual threads would let many requests wait cheaply.
4. **Statistics.** They are calculated on every request. With a lot of data, I would store daily summaries.

## Bottlenecks

- **The Gemini quota.** The free tier has a daily limit. The cache helps with hints, but every code check is a new call.
- **Popular new problems.** Everyone waits for the first generation. Creating hints for well-known problems in advance would help.
- **The connection pool of 5.** Enough for short queries, and a reason never to hold a connection during an AI call.
- **Cold starts.** Render's free plan sleeps when idle.

## Security summary

Strong: secrets only on the server, BCrypt, signed tokens, exact limits, a cache that cannot be poisoned, checked AI output, no stored code.
Open: no email verification, so one person can create several accounts and get more hints. A single token cannot be revoked, only the whole account can be deleted.

## Future improvements

1. Email verification and password reset
2. Refresh tokens
3. A second AI call that judges whether a hint reveals too much
4. "Was this hint helpful?" feedback, to find and regenerate bad hints
5. Support for other sites, by adding a second file next to `lib/leetcode.ts`

## Before you put it on your resume

Fill in only numbers you have measured:

- Built and published a Chrome extension used by **[X]** students that gives step-by-step LeetCode hints without revealing solutions.
- Designed a Spring Boot and PostgreSQL backend with a shared hint cache that cut AI calls by **[Y]%**, and daily limits that stay exact under parallel requests. Deployed with Docker and GitHub Actions.
