import { useCallback, useState } from 'react';
import Login from './components/Login';
import Register from './components/Register';
import LockScreen from './components/LockScreen';
import Vault from './components/Vault';
import { getSession } from './utils/session';

// wybiera ekran: logowanie / rejestracja / blokada / sejf
function App() {
    const [session, setSession] = useState(getSession); // { email } albo null
    // flaga w localStorage, zeby odswiezenie strony nie omijalo blokady
    const [locked, setLocked] = useState(localStorage.getItem('locked') === 'yes');
    const [screen, setScreen] = useState('login');
    const [notice, setNotice] = useState('');

    const login = () => {
        localStorage.removeItem('locked');
        setLocked(false);
        setNotice('');
        setSession(getSession());
    };

    // useCallback = ta sama funkcja przy kazdym renderze, inaczej licznik blokady startowalby od nowa
    const lock = useCallback(() => {
        localStorage.setItem('locked', 'yes');
        setLocked(true);
    }, []);

    const unlock = () => {
        localStorage.removeItem('locked');
        setLocked(false);
    };

    const logout = (message = '') => {
        localStorage.removeItem('token');
        localStorage.removeItem('locked');
        setSession(null);
        setLocked(false);
        setNotice(message);
        setScreen('login');
    };

    if (session && locked) {
        return <LockScreen email={session.email} onUnlock={unlock} onLogout={logout} />;
    }
    if (session) {
        return <Vault email={session.email} onLock={lock} onLogout={logout} />;
    }
    if (screen === 'register') {
        return (
            <Register
                onRegistered={() => { setNotice('Konto utworzone. Możesz się zalogować.'); setScreen('login'); }}
                onGoToLogin={() => setScreen('login')}
            />
        );
    }
    return <Login notice={notice} onLogin={login} onGoToRegister={() => setScreen('register')} />;
}

export default App;
