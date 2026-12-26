function base64UrlToUint8Array(base64Url) {
    const padding = "=".repeat((4 - (base64Url.length % 4)) % 4);
    const base64 = (base64Url + padding).replace(/-/g, "+").replace(/_/g, "/");
    const raw = atob(base64);
    const bytes = new Uint8Array(raw.length);
    for (let i = 0; i < raw.length; i++) {
        bytes[i] = raw.charCodeAt(i);
    }
    return bytes;
}

function bufferToBase64Url(buffer) {
    const bytes = new Uint8Array(buffer);
    let binary = "";
    for (let i = 0; i < bytes.byteLength; i++) {
        binary += String.fromCharCode(bytes[i]);
    }
    return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function setPasskeyLoginError(msg) {
    const el = document.getElementById("passkey-login-error");
    if (el) el.textContent = msg;
}

window.loginWithPasskey = async function() {
    setPasskeyLoginError("");
    if (!window.PublicKeyCredential || !navigator.credentials) {
        setPasskeyLoginError("Current browser does not support passkeys.");
        return;
    }

    try {
        const optRes = await fetch("/auth/passkey/login/options", { method: "POST" });
        if (!optRes.ok) {
            setPasskeyLoginError("Failed to start passkey sign-in.");
            return;
        }
        const options = await optRes.json();
        const publicKey = {
            challenge: base64UrlToUint8Array(options.challenge),
            rpId: options.rpId,
            timeout: options.timeout,
            userVerification: options.userVerification,
            allowCredentials: (options.allowCredentials || []).map((c) => ({
                type: c.type,
                id: base64UrlToUint8Array(c.id),
            })),
        };

        const credential = await navigator.credentials.get({ publicKey });
        if (!credential) return;

        const payload = {
            id: credential.id,
            rawId: bufferToBase64Url(credential.rawId),
            type: credential.type,
            response: {
                clientDataJSON: bufferToBase64Url(credential.response.clientDataJSON),
                authenticatorData: bufferToBase64Url(credential.response.authenticatorData),
                signature: bufferToBase64Url(credential.response.signature),
                userHandle: credential.response.userHandle
                    ? bufferToBase64Url(credential.response.userHandle)
                    : null,
            },
        };

        const body = new URLSearchParams({
            challenge: options.challenge,
            responseJson: JSON.stringify(payload),
        });
        const verifyRes = await fetch("/auth/passkey/login/verify", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body,
        });
        if (!verifyRes.ok) {
            setPasskeyLoginError("Passkey sign-in failed. Please try again.");
            return;
        }

        const redirectInput = document.querySelector('input[name="redirect"]');
        const redirectTarget = redirectInput && redirectInput.value ? redirectInput.value : "/";
        window.location.href = redirectTarget;
    } catch (err) {
        if (err && (err.name === "AbortError" || err.name === "NotAllowedError")) {
            return;
        }
        console.error("Passkey login failed", err);
        setPasskeyLoginError("Passkey sign-in failed. Please try again.");
    }
};
