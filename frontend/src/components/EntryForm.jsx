import { useState } from 'react';
import { parseTags } from '../utils/vault';

// formularz dodawania i edycji wpisu; entry = null przy nowym wpisie
export default function EntryForm({ entry, onSave, onCancel }) {
    const [domainName, setDomainName] = useState(entry ? entry.domainName : '');
    const [login, setLogin] = useState(entry ? entry.login : '');
    const [password, setPassword] = useState(entry ? entry.password : '');
    const [tags, setTags] = useState(entry ? entry.tags.join(', ') : '');

    const submit = (e) => {
        e.preventDefault();
        onSave({ domainName, login, password, tags: parseTags(tags) });
    };

    return (
        <form className="card" onSubmit={submit}>
            <h2>{entry ? 'Edytuj wpis' : 'Nowy wpis'}</h2>
            <label htmlFor="domain">Serwis</label>
            <input id="domain" required autoFocus value={domainName} onChange={(e) => setDomainName(e.target.value)} />
            <label htmlFor="login">Login</label>
            <input id="login" required value={login} onChange={(e) => setLogin(e.target.value)} />
            <label htmlFor="entry-password">Hasło</label>
            <input id="entry-password" type="password" required value={password} onChange={(e) => setPassword(e.target.value)} />
            <label htmlFor="tags">Tagi, oddzielone przecinkami</label>
            <input id="tags" placeholder="np. praca, bank" value={tags} onChange={(e) => setTags(e.target.value)} />
            <div className="buttons">
                <button type="submit" className="primary">Zapisz</button>
                <button type="button" onClick={onCancel}>Anuluj</button>
            </div>
        </form>
    );
}
