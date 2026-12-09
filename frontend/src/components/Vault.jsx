import { useEffect, useState } from 'react';
import { authFetch } from '../utils/authFetch';
import { useAutoLock } from '../utils/autoLock';
import { copyPassword } from '../utils/clipboard';
import { collectTags, formatDate, matchesSearch, tagColor } from '../utils/vault';
import EntryForm from './EntryForm';

export default function Vault({ email, onLock, onLogout }) {
    const [entries, setEntries] = useState([]);
    const [revealed, setRevealed] = useState({}); // id wpisu -> odszyfrowane haslo
    const [search, setSearch] = useState('');
    const [activeTag, setActiveTag] = useState(null);
    const [editing, setEditing] = useState(null); // null = brak formularza, 'new' = nowy wpis, obiekt = edytowany wpis
    const [message, setMessage] = useState('');

    const secondsLeft = Math.max(0, useAutoLock(onLock));

    // kazde zapytanie do sejfu idzie tedy: 401/403 = token wygasl -> wyloguj
    const api = async (url, options) => {
        const response = await authFetch(url, options);
        if (response.status === 401 || response.status === 403) {
            onLogout('Sesja wygasła. Zaloguj się ponownie.');
            throw new Error('Sesja wygasła.');
        }
        if (!response.ok) {
            throw new Error('Błąd serwera.');
        }
        return response;
    };

    const loadEntries = () =>
        api('/api/vault/all')
            .then((response) => response.json())
            .then((data) => {
                setEntries(data);
                setRevealed({});
            })
            .catch((err) => setMessage(err.message));

    // raz, po wejsciu do sejfu (jak @PostConstruct)
    useEffect(() => { loadEntries(); }, []); // eslint-disable-line react-hooks/exhaustive-deps

    // haslo jest odszyfrowywane na zadanie, lista z /all ich nie zawiera
    const getPassword = async (id) => revealed[id] ?? (await api(`/api/vault/${id}/password`)).text();

    const toggleReveal = async (id) => {
        try {
            const password = revealed[id] ? null : await getPassword(id);
            setRevealed((prev) => ({ ...prev, [id]: password }));
        } catch (err) {
            setMessage(err.message);
        }
    };

    const copy = async (entry) => {
        try {
            await copyPassword(await getPassword(entry.id));
            setMessage(`Skopiowano hasło do ${entry.domainName}. Zniknie ze schowka za 30 s.`);
        } catch (err) {
            setMessage(err.message);
        }
    };

    const edit = async (entry) => {
        try {
            setEditing({ ...entry, password: await getPassword(entry.id) });
        } catch (err) {
            setMessage(err.message);
        }
    };

    const remove = async (entry) => {
        if (!window.confirm(`Usunąć wpis ${entry.domainName}?`)) return;
        try {
            await api(`/api/vault/delete/${entry.id}`, { method: 'DELETE' });
            setMessage('Usunięto wpis.');
            loadEntries();
        } catch (err) {
            setMessage(err.message);
        }
    };

    const save = async (data) => {
        const isNew = editing === 'new';
        try {
            await api(isNew ? '/api/vault/add' : `/api/vault/${editing.id}`, {
                method: isNew ? 'POST' : 'PUT',
                body: JSON.stringify(data),
            });
            setEditing(null);
            setMessage(isNew ? 'Dodano wpis.' : 'Zapisano zmiany.');
            loadEntries();
        } catch (err) {
            setMessage(err.message);
        }
    };

    const tags = collectTags(entries);
    const visible = entries.filter((entry) =>
        (activeTag === null || entry.tags.includes(activeTag)) && matchesSearch(entry, search));
    const countdown = `${Math.floor(secondsLeft / 60)}:${String(secondsLeft % 60).padStart(2, '0')}`;

    return (
        <main className="page">
            <header className="top">
                <h1>passwd</h1>
                <span className="hint">{email}</span>
                <span className={secondsLeft <= 60 ? 'countdown soon' : 'countdown'}>Blokada za {countdown}</span>
                <button onClick={onLock}>Zablokuj</button>
                <button onClick={() => onLogout()}>Wyloguj</button>
            </header>

            {message && <p className="info">{message}</p>}

            {editing ? (
                <EntryForm
                    key={editing === 'new' ? 'new' : editing.id}
                    entry={editing === 'new' ? null : editing}
                    onSave={save}
                    onCancel={() => setEditing(null)}
                />
            ) : (
                <button className="primary" onClick={() => setEditing('new')}>+ Dodaj hasło</button>
            )}

            {/* list="tag-list" podpina <datalist> - przegladarka sama pokazuje rozwijana liste tagow i filtruje ja przy pisaniu */}
            <input
                className="search"
                list="tag-list"
                placeholder="Szukaj po nazwie, loginie lub tagu"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
            />
            <datalist id="tag-list">
                {tags.map((tag) => <option key={tag} value={tag} />)}
            </datalist>

            <div className="buttons">
                <button className={activeTag === null ? 'active' : ''} onClick={() => setActiveTag(null)}>Wszystkie</button>
                {tags.map((tag) => (
                    <button
                        key={tag}
                        style={tagColor(tag)}
                        className={activeTag === tag ? 'selected' : ''}
                        onClick={() => setActiveTag(tag)}
                    >
                        {tag}
                    </button>
                ))}
            </div>

            {visible.length === 0 && <p className="hint">Brak wpisów.</p>}

            {visible.map((entry) => (
                <div key={entry.id} className="entry">
                    <div>
                        <strong>{entry.domainName}</strong> <span className="hint">{entry.login}</span>
                        <div>{entry.tags.map((tag) => <span key={tag} className="tag" style={tagColor(tag)}>{tag}</span>)}</div>
                        <code>{revealed[entry.id] ?? '••••••••'}</code>
                        {entry.createdAt && (
                            <div className="hint">
                                dodano {formatDate(entry.createdAt)}
                                {entry.updatedAt && ` · zmieniono ${formatDate(entry.updatedAt)}`}
                            </div>
                        )}
                    </div>
                    <div className="buttons">
                        <button onClick={() => toggleReveal(entry.id)}>{revealed[entry.id] ? 'Ukryj' : 'Pokaż'}</button>
                        <button onClick={() => copy(entry)}>Kopiuj</button>
                        <button onClick={() => edit(entry)}>Edytuj</button>
                        <button className="danger" onClick={() => remove(entry)}>Usuń</button>
                    </div>
                </div>
            ))}
        </main>
    );
}
