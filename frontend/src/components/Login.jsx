import { useState } from 'react';

// krok 1: email + haslo -> backend wysyla kod OTP mailem
// krok 2: kod OTP -> backend zwraca token JWT
// 429 = 3 bledne kody, backend zablokowal konto na 5 minut

const LOCKED = 'Konto jest zablokowane na 5 minut po 3 błędnych kodach. Spróbuj później.';

export default function Login({ notice, onLogin, onGoToRegister }) {
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [code, setCode] = useState('');
    const [codeSent, setCodeSent] = useState(false);
    const [error, setError] = useState('');

    const sendCode = async (e) => {
        e.preventDefault();
        setError('');
        try {
            const response = await fetch('/api/auth/login', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email, password }),
            });
            if (response.ok) {
                setCodeSent(true);
            } else if (response.status === 429) {
                setError(LOCKED);
            } else {
                setError('Nieprawidłowy e-mail lub hasło.');
            }
        } catch {
            setError('Brak połączenia z serwerem.');
        }
    };

    const verifyCode = async (e) => {
        e.preventDefault();
        setError('');
        try {
            const response = await fetch('/api/auth/login/verify', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email, code }),
            });
            if (response.ok) {
                localStorage.setItem('token', await response.text());
                onLogin();
            } else if (response.status === 429) {
                setError(LOCKED);
            } else {
                setError('Kod jest nieprawidłowy albo wygasł.');
            }
        } catch {
            setError('Brak połączenia z serwerem.');
        }
    };

    if (codeSent) {
        return (
            <main className="page narrow">
                <h1>Kod z maila</h1>
                <p>Wysłaliśmy 6-cyfrowy kod na {email}. Jest ważny 2 minuty.</p>
                {error && <p className="error">{error}</p>}
                <form onSubmit={verifyCode}>
                    <label htmlFor="code">Kod</label>
                    <input id="code" required autoFocus value={code} onChange={(e) => setCode(e.target.value)} />
                    <div className="buttons">
                        <button type="submit" className="primary">Zaloguj</button>
                        <button type="button" onClick={() => setCodeSent(false)}>Wróć</button>
                    </div>
                </form>
                <p className="hint">
                    Środowisko testowe: maile trafiają do <a href="http://localhost:1080" target="_blank" rel="noreferrer">MailDev</a>.
                </p>
            </main>
        );
    }

    return (
        <main className="page narrow">
            <h1>passwd – logowanie</h1>
            {notice && <p className="info">{notice}</p>}
            {error && <p className="error">{error}</p>}
            <form onSubmit={sendCode}>
                <label htmlFor="email">E-mail</label>
                <input id="email" type="email" required autoFocus value={email} onChange={(e) => setEmail(e.target.value)} />
                <label htmlFor="password">Hasło główne</label>
                <input id="password" type="password" required value={password} onChange={(e) => setPassword(e.target.value)} />
                <div className="buttons">
                    <button type="submit" className="primary">Dalej</button>
                    <button type="button" onClick={onGoToRegister}>Załóż konto</button>
                </div>
            </form>
        </main>
    );
}
