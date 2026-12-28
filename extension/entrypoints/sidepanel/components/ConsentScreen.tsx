import { type FormEvent, useState } from 'react';

import { PRIVACY_URL } from '@/lib/config';

/** The first screen. HintCoach reads and sends nothing until the user agrees here. */
export function ConsentScreen({ onAgree }: { onAgree: () => void }) {
  const [adult, setAdult] = useState(false);

  function submit(event: FormEvent) {
    event.preventDefault();
    onAgree();
  }

  return (
    <main className="consent">
      <h1>Before you start</h1>
      <p>HintCoach needs this data to work:</p>
      <ul className="findings">
        <li><strong>The LeetCode problem you open:</strong> its title, difficulty and text, to create hints.</li>
        <li><strong>Your code,</strong> only when you click “Analyze my code”. We never save it.</li>
        <li><strong>Your email and password,</strong> for your account. We store the password only as a hash.</li>
        <li><strong>Your activity in HintCoach:</strong> which hints you opened and when, for your progress and limits.</li>
      </ul>
      <p className="notice">
        The problem text and your code also go to <strong>Google Gemini</strong>. Google may use them to improve its
        products, and people may read them. Do not submit confidential code.
      </p>
      <p>
        We sell no data and show no ads. You can delete your account at any time.{' '}
        <a href={PRIVACY_URL} target="_blank" rel="noreferrer">Privacy policy</a>
      </p>
      <form onSubmit={submit}>
        <label className="check">
          <input type="checkbox" checked={adult} onChange={(event) => setAdult(event.target.checked)} />
          I am 18 or older
        </label>
        <button className="button" disabled={!adult}>I agree</button>
      </form>
      <p className="muted small">If you do not agree, close this panel. Nothing is read or sent.</p>
    </main>
  );
}
