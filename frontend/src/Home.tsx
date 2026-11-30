import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { apiClient } from './api/client';
import { useAuth } from './auth/AuthContext';
import airLogo from './assets/images/Air-logo.png';
import computradeLogo from './assets/images/computrade logo big.jpg';
import humanCentricVideo from './assets/video/HumanCentric.mp4';

type PingState =
  { kind: 'loading' } | { kind: 'success'; status: string } | { kind: 'error' };

function Home() {
  const [pingState, setPingState] = useState<PingState>({ kind: 'loading' });
  const { state: auth, logout } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    let active = true;

    void apiClient
      .GET('/ping')
      .then(({ data, error }) => {
        if (!active) {
          return;
        }

        if (error || !data) {
          setPingState({ kind: 'error' });
          return;
        }

        setPingState({ kind: 'success', status: data.status });
      })
      .catch(() => {
        if (active) {
          setPingState({ kind: 'error' });
        }
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <main className="page">
      <section className="status-card" aria-labelledby="page-title">
        <div className="logos">
          <img className="logo" src={computradeLogo} alt="Computrade logo" />
          <img
            className="logo logo-air"
            src={airLogo}
            alt="JetBrains Air logo"
          />
        </div>
        <p className="eyebrow">Portfolio Management · Learning edition</p>
        <h1 id="page-title">Computrade Lite</h1>
        <h2 className="welcome-title">Welcome to the course!</h2>
        <p className="welcome">
          JetBrains Air: Work with Parallel AI Agents in IntelliJ (Claude Code,
          Codex, Junie)
        </p>
        {auth.kind === 'loggedOut' && (
          <p>
            <button
              className="primary-button"
              type="button"
              onClick={() => void navigate('/login')}
            >
              Log in
            </button>
          </p>
        )}
        {auth.kind === 'loggedIn' && (
          <p className="user-bar">
            <span className="user-name">{auth.user.displayName}</span>
            <button
              className="secondary-button"
              type="button"
              onClick={() => void logout()}
            >
              Log out
            </button>
          </p>
        )}
        <p>
          <Link className="portfolio-link" to="/portfolio">
            My portfolio
          </Link>
        </p>
        <video
          className="hero-video"
          src={humanCentricVideo}
          autoPlay
          muted
          loop
          playsInline
          aria-label="Human Centric video"
        />
        {pingState.kind === 'loading' && (
          <p role="status">Checking the backend…</p>
        )}
        {pingState.kind === 'success' && (
          <p>
            {pingState.status === 'ok' ? (
              <span className="icon-ok" role="img" aria-label="OK">
                ✓
              </span>
            ) : (
              <span className="icon-fail" role="img" aria-label="Not OK">
                ✗
              </span>
            )}{' '}
            Backend: {pingState.status}
          </p>
        )}
        {pingState.kind === 'error' && (
          <p role="alert">
            <span className="icon-fail" role="img" aria-label="Not OK">
              ✗
            </span>{' '}
            Backend unavailable. Make sure the back end is running and try
            again.
          </p>
        )}
      </section>
    </main>
  );
}

export default Home;
