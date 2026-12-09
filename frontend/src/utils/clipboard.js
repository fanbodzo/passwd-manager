let clearTimer;

// kopiuje haslo i po 30 s czysci schowek
export async function copyPassword(password) {
    await navigator.clipboard.writeText(password);
    clearTimeout(clearTimer);
    clearTimer = setTimeout(clearClipboard, 30_000);
}

function clearClipboard() {
    // przegladarka pozwala pisac do schowka tylko gdy karta jest aktywna;
    // jesli uzytkownik jest w innym oknie, czyscimy, gdy wroci
    navigator.clipboard.writeText('').catch(() => {
        window.addEventListener('focus', clearClipboard, { once: true });
    });
}
