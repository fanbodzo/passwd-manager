// "praca, Bank ,  " -> ["praca", "Bank"]; reszte (male litery, bez #) robi backend w VaultService
export function parseTags(text) {
    return text.split(',').map((tag) => tag.trim()).filter((tag) => tag !== '');
}

// wszystkie tagi uzytkownika, bez powtorzen, alfabetycznie - do przyciskow filtra
export function collectTags(entries) {
    const tags = new Set(entries.flatMap((entry) => entry.tags));
    return [...tags].sort();
}

// data z backendu "2026-11-03T19:05:12.123" -> "03.11.2026 19:05"
export function formatDate(isoText) {
    return `${isoText.slice(8, 10)}.${isoText.slice(5, 7)}.${isoText.slice(0, 4)} ${isoText.slice(11, 16)}`;
}

// kazdy tag ma zawsze ten sam kolor, liczony z nazwy: litery -> liczba 0-359 -> odcien koloru (hsl)
export function tagColor(tag) {
    let hue = 0;
    for (const letter of tag) {
        hue = (hue * 31 + letter.charCodeAt(0)) % 360;
    }
    return { background: `hsl(${hue} 70% 90%)`, color: `hsl(${hue} 60% 25%)` };
}

// wyszukiwarka: szuka w nazwie serwisu, loginie i tagach
export function matchesSearch(entry, search) {
    const text = search.trim().toLowerCase();
    if (text === '') return true;
    return entry.domainName.toLowerCase().includes(text)
        || entry.login.toLowerCase().includes(text)
        || entry.tags.some((tag) => tag.includes(text));
}
