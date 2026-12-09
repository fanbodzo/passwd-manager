import { useState } from 'react';
import { authFetch } from '../utils/authFetch';

// token JWT nadal jest, wiec do odblokowania wystarczy haslo glowne (bez kodu OTP)
export default function LockScreen({ email, onUnlock, onLogout }) {
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');

    const unlock = async (e) => {
        e.preventDefault();
        setError('');
        try {
            const response = await authFetch('/api/auth/unlock', {
                method: 'POST',
                body: JSON.stringify({ password }),
            });
            if (response.ok) {
                onUnlock();
            } else if (response.status === 401) {
                onLogout('Sesja wygasła. Zaloguj się ponownie.');
            } else {
                setError('Nieprawidłowe hasło.');
                setPassword('');
            }
        } catch {
            setError('Brak połączenia z serwerem.');
        }
    };

    return (
        <main className="page narrow">
            <h1>Sejf zablokowany</h1>
            <p>Wpisz hasło główne dla {email}.</p>
            {error && <p className="error">{error}</p>}
            <form onSubmit={unlock}>
                <label htmlFor="unlock-password">Hasło główne</label>
                <input id="unlock-password" type="password" required autoFocus value={password} onChange={(e) => setPassword(e.target.value)} />
                <div className="buttons">
                    <button type="submit" className="primary">Odblokuj</button>
                    <button type="button" onClick={() => onLogout()}>Wyloguj</button>
                </div>
            </form>
        </main>
    );
}
