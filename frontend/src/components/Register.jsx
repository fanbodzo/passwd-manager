import { useState } from 'react';

export default function Register({ onRegistered, onGoToLogin }) {
    const [name, setName] = useState('');
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');

    const register = async (e) => {
        e.preventDefault();
        setError('');
        try {
            const response = await fetch('/api/auth/register', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ name, email, password }),
            });
            if (response.ok) {
                onRegistered();
            } else {
                setError(await response.text() || 'Rejestracja nie powiodła się.');
            }
        } catch {
            setError('Brak połączenia z serwerem.');
        }
    };

    return (
        <main className="page narrow">
            <h1>passwd – nowe konto</h1>
            {error && <p className="error">{error}</p>}
            <form onSubmit={register}>
                <label htmlFor="name">Imię</label>
                <input id="name" required minLength={2} autoFocus value={name} onChange={(e) => setName(e.target.value)} />
                <label htmlFor="email">E-mail</label>
                <input id="email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
                <label htmlFor="password">Hasło główne (min. 8 znaków)</label>
                <input id="password" type="password" required minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} />
                <div className="buttons">
                    <button type="submit" className="primary">Utwórz konto</button>
                    <button type="button" onClick={onGoToLogin}>Mam już konto</button>
                </div>
            </form>
        </main>
    );
}
