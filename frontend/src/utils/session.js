// czyta email i czas waznosci z tokenu JWT w localStorage
// (podpisu nie sprawdzamy - to robi backend przy kazdym zapytaniu)
export function getSession() {
    const token = localStorage.getItem('token');
    if (!token) return null;

    try {
        const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
        if (payload.exp * 1000 < Date.now()) {
            localStorage.removeItem('token');
            return null;
        }
        return { email: payload.sub };
    } catch {
        localStorage.removeItem('token');
        return null;
    }
}
