import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { useAuth } from './auth/AuthContext';

export function safeNext(next: string | null): string {
  if (
    next &&
    next.startsWith('/') &&
    !next.startsWith('//') &&
    !next.includes('\\')
  ) {
    return next;
  }
  return '/portfolio';
}

function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setMessage(null);
    const result = await login(username, password);
    setSubmitting(false);

    if (result === 'ok') {
      void navigate(safeNext(searchParams.get('next')), { replace: true });
      return;
    }
    setPassword('');
    setMessage(
      result === 'invalid'
        ? 'Invalid username or password'
        : 'Something went wrong, please try again',
    );
  }

  return (
    <main className="page">
      <section className="status-card" aria-labelledby="page-title">
        <p className="eyebrow">Computrade Lite</p>
        <h1 id="page-title">Log in</h1>
        <form
          className="login-form"
          onSubmit={(event) => void handleSubmit(event)}
        >
          <label className="form-field">
            Username
            <input
              type="text"
              name="username"
              autoComplete="username"
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              required
              maxLength={50}
            />
          </label>
          <label className="form-field">
            Password
            <input
              type="password"
              name="password"
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
              maxLength={100}
            />
          </label>
          {message && (
            <p className="form-error" role="alert">
              {message}
            </p>
          )}
          <button
            className="primary-button"
            type="submit"
            disabled={submitting}
          >
            Log in
          </button>
        </form>
        <p>
          <Link className="portfolio-link" to="/">
            ← Home
          </Link>
        </p>
      </section>
    </main>
  );
}

export default LoginPage;
