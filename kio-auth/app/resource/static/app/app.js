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
        setPasskeyLoginError("当前浏览器不支持 Passkey。");
        return;
    }

    try {
        const optRes = await fetch("/login/passkey/options", { method: "POST" });
        if (!optRes.ok) {
            setPasskeyLoginError("无法发起 Passkey 登录。");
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
        const verifyRes = await fetch("/login/passkey/verify", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body,
        });
        if (!verifyRes.ok) {
            setPasskeyLoginError("Passkey 登录失败，请重试。");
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
        setPasskeyLoginError("Passkey 登录失败，请重试。");
    }
};

function setPasskeyManageError(msg) {
    const el = document.getElementById("passkey-manage-error");
    if (el) el.textContent = msg;
}

window.registerPasskey = async function() {
    setPasskeyManageError("");
    if (!window.PublicKeyCredential || !navigator.credentials) {
        setPasskeyManageError("当前浏览器不支持 Passkey。");
        return;
    }

    const addBtn = document.getElementById("passkey-add-btn");
    const labelInput = document.getElementById("passkey-label");
    if (addBtn) addBtn.disabled = true;

    try {
        const optRes = await fetch("/account/passkey/register/options", { method: "POST" });
        if (!optRes.ok) {
            setPasskeyManageError("无法获取 Passkey 注册参数。");
            return;
        }
        const options = await optRes.json();
        const publicKey = {
            challenge: base64UrlToUint8Array(options.challenge),
            rp: options.rp,
            user: {
                id: base64UrlToUint8Array(options.user.id),
                name: options.user.name,
                displayName: options.user.displayName,
            },
            pubKeyCredParams: options.pubKeyCredParams,
            timeout: options.timeout,
            attestation: options.attestation,
            authenticatorSelection: options.authenticatorSelection,
            excludeCredentials: (options.excludeCredentials || []).map((c) => ({
                type: c.type,
                id: base64UrlToUint8Array(c.id),
            })),
        };

        const credential = await navigator.credentials.create({ publicKey });
        if (!credential) return;

        const payload = {
            id: credential.id,
            rawId: bufferToBase64Url(credential.rawId),
            type: credential.type,
            response: {
                clientDataJSON: bufferToBase64Url(credential.response.clientDataJSON),
                attestationObject: bufferToBase64Url(credential.response.attestationObject),
            },
        };

        const label = labelInput ? labelInput.value.trim() : "";
        const body = new URLSearchParams({
            challenge: options.challenge,
            responseJson: JSON.stringify(payload),
            label,
        });
        const verifyRes = await fetch("/account/passkey/register/verify", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body,
        });
        if (!verifyRes.ok) {
            const msg = await verifyRes.text();
            setPasskeyManageError(msg || "Passkey 注册失败。");
            return;
        }

        if (labelInput) labelInput.value = "";
        if (window.htmx) {
            await window.htmx.ajax("GET", "/account/passkey", {
                target: "#passkey-list-items",
                select: "#passkey-list-items",
                swap: "outerHTML",
            });
        } else {
            window.location.reload();
        }
    } catch (err) {
        if (err && (err.name === "AbortError" || err.name === "NotAllowedError")) {
            return;
        }
        console.error("Passkey registration failed", err);
        setPasskeyManageError("Passkey 注册失败，请重试。");
    } finally {
        if (addBtn) addBtn.disabled = false;
    }
};

let activeAvatarPreviewUrl = null;

document.addEventListener("change", (event) => {
    const input = event.target;
    if (!input || input.id !== "avatar") return;

    const file = input.files && input.files[0];
    if (!file) return;

    if (activeAvatarPreviewUrl) {
        URL.revokeObjectURL(activeAvatarPreviewUrl);
    }
    const url = URL.createObjectURL(file);
    activeAvatarPreviewUrl = url;

    const wrap = document.getElementById("avatar-preview-wrap");
    if (wrap) {
        let img = wrap.querySelector("img");
        if (!img) {
            img = document.createElement("img");
            img.className = "settings-avatar-preview user-avatar-image";
            img.alt = "头像预览";
            wrap.replaceChildren(img);
        }
        img.src = url;
    }

    const hint = document.getElementById("avatar-file-name");
    if (hint) {
        hint.textContent = file.name;
    }

    const submitBtn = document.getElementById("avatar-submit-btn");
    if (submitBtn) {
        submitBtn.disabled = false;
    }

    const err = document.getElementById("avatar-error");
    if (err) {
        err.textContent = "";
    }
});
