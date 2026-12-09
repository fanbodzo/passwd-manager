import { useEffect, useState } from 'react';

const LOCK_AFTER_SECONDS = 5 * 60;

// liczy czas od ostatniego ruchu myszy / klawisza; po 5 min bez ruchu wola onLock().
// zwraca ile sekund zostalo - Vault pokazuje to jako odliczanie
export function useAutoLock(onLock) {
    const [secondsLeft, setSecondsLeft] = useState(LOCK_AFTER_SECONDS);

    useEffect(() => {
        let lastActivity = Date.now();
        const onActivity = () => { lastActivity = Date.now(); };

        // co sekunde: ile zostalo? (liczone z zegara, bo w karcie w tle setInterval potrafi sie spozniac)
        const timer = setInterval(() => {
            const left = LOCK_AFTER_SECONDS - Math.floor((Date.now() - lastActivity) / 1000);
            setSecondsLeft(left);
            if (left <= 0) onLock();
        }, 1000);

        window.addEventListener('mousemove', onActivity);
        window.addEventListener('keydown', onActivity);
        return () => {
            clearInterval(timer);
            window.removeEventListener('mousemove', onActivity);
            window.removeEventListener('keydown', onActivity);
        };
    }, [onLock]);

    return secondsLeft;
}
