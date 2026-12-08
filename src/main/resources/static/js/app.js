"use strict";

/**
 * Demo Blog — single-page frontend.
 *
 * The backend exposes a stateless JSON API guarded by HTTP Basic authentication.
 * Every API call is made through `apiFetch`, which attaches the stored Basic
 * credentials, parses JSON defensively, and redirects to the login panel when
 * the credentials stop working.
 */

const AUTH_TOKEN_KEY = "authToken";

/**
 * Application state. Keeping it in one object makes the current user, feed
 * filter, and open post explicit instead of scattering them across the DOM.
 */
const state = {
    // Base64 of "username:password". Read once at startup and refreshed on login.
    token: sessionStorage.getItem(AUTH_TOKEN_KEY),
    currentUser: null,
    posts: [],
    selectedPostId: null,
    selectedPost: null,
    filterTag: "",
    isEditing: false,
};

const els = {};

/* ==========================================================================
   Small DOM and formatting helpers
   ========================================================================== */

function byId(id) {
    return document.getElementById(id);
}

function setText(element, value) {
    if (element) {
        element.textContent = value == null ? "" : String(value);
    }
}

function setAlert(element, message, type = "error") {
    if (!element) {
        return;
    }

    element.textContent = message || "";
    element.classList.toggle("alert-error", Boolean(message) && type === "error");
    element.classList.toggle("alert-success", Boolean(message) && type === "success");
    element.hidden = !message;
}

function setStatus(element, message, isError = false) {
    if (!element) {
        return;
    }

    element.textContent = message || "";
    element.classList.toggle("is-error", Boolean(message) && isError);
}

function setBusy(button, busy, busyLabel) {
    if (!button) {
        return;
    }

    if (busy) {
        button.dataset.idleLabel = button.textContent;
        button.textContent = busyLabel || "Working…";
    } else {
        button.textContent = button.dataset.idleLabel || button.textContent;
    }

    button.disabled = busy;
}

function initial(value) {
    const text = String(value || "?").trim();
    return text ? text.charAt(0).toUpperCase() : "?";
}

const dateFormatter = new Intl.DateTimeFormat(undefined, {
    dateStyle: "medium",
    timeStyle: "short",
});

function formatDate(value) {
    if (!value) {
        return "";
    }

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) {
        return String(value);
    }

    return dateFormatter.format(date);
}

function scrollToElement(element) {
    if (!element) {
        return;
    }

    const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    element.scrollIntoView({ behavior: reduceMotion ? "auto" : "smooth", block: "start" });
}

function labelForField(field) {
    const spaced = String(field).replace(/([a-z0-9])([A-Z])/g, "$1 $2");
    return spaced.charAt(0).toUpperCase() + spaced.slice(1);
}

/**
 * Turns a validation object, error payload, or HTTP status into one message.
 * Validation responses arrive as {field: message} objects.
 */
function errorMessageFrom(data, status) {
    if (typeof data === "string" && data.trim()) {
        return data.trim();
    }

    if (data && typeof data === "object" && !Array.isArray(data)) {
        const ignored = new Set(["error", "status", "path", "timestamp", "trace"]);

        const messages = Object.entries(data)
            .filter(([field, value]) => typeof value === "string" && value.trim() && !ignored.has(field))
            .map(([field, value]) => (field === "message" ? value : `${labelForField(field)}: ${value}`));

        if (messages.length) {
            return messages.join(" ");
        }
    }

    switch (status) {
        case 400:
            return "Please check the form and try again.";
        case 401:
            return "Invalid username or password.";
        case 403:
            return "You are not allowed to do that.";
        case 404:
            return "That item could not be found.";
        case 409:
            return "That username or email is already registered.";
        case 500:
            return "The server encountered an error. Please try again.";
        default:
            return `Request failed (${status}).`;
    }
}

/**
 * Creates the Base64 token used by HTTP Basic auth.
 *
 * A plain `btoa(username + ":" + password)` throws when the password contains
 * non-Latin-1 characters, so the string is encoded as UTF-8 bytes first and
 * then converted to binary for `btoa`.
 */
function makeBasicToken(username, password) {
    const bytes = new TextEncoder().encode(`${username}:${password}`);
    let binary = "";

    for (const byte of bytes) {
        binary += String.fromCharCode(byte);
    }

    return btoa(binary);
}

/* ==========================================================================
   Authentication token and API helper
   ========================================================================== */

function storeToken(token) {
    // DEMO ONLY: HTTP Basic has no server-side session, so this tab keeps the
    // Base64 credentials and replays them on every request. Real applications
    // should use HTTPS plus short-lived tokens or secure, HttpOnly cookies.
    state.token = token;
    sessionStorage.setItem(AUTH_TOKEN_KEY, token);
}

function clearToken() {
    state.token = null;
    sessionStorage.removeItem(AUTH_TOKEN_KEY);
}

/**
 * Single entry point for every API request.
 *
 * @param {string} path API path, for example "/api/posts".
 * @param {object} options fetch options plus:
 *   - token: explicit Base64 token (used to test login credentials)
 *   - skipAuthReset: do not clear the session on a 401 (login attempts)
 */
async function apiFetch(path, options = {}) {
    const {
        token = state.token,
        skipAuthReset = false,
        headers: extraHeaders,
        ...fetchOptions
    } = options;

    const headers = new Headers(extraHeaders || {});
    headers.set("Accept", "application/json");

    if (fetchOptions.body !== undefined && !headers.has("Content-Type")) {
        headers.set("Content-Type", "application/json");
    }

    if (token) {
        headers.set("Authorization", `Basic ${token}`);
    }

    let response;
    try {
        response = await fetch(path, { ...fetchOptions, headers });
    } catch (cause) {
        const error = new Error("Could not reach the server. Check your connection and try again.");
        error.cause = cause;
        throw error;
    }

    let data = null;
    if (response.status !== 204) {
        const text = await response.text();
        if (text) {
            try {
                data = JSON.parse(text);
            } catch {
                // A non-JSON body is possible for framework error pages; ignore it.
                data = null;
            }
        }
    }

    if (!response.ok) {
        if (response.status === 401 && !skipAuthReset) {
            handleSessionExpired();
        }

        const error = new Error(errorMessageFrom(data, response.status));
        error.status = response.status;
        error.data = data;
        throw error;
    }

    return data;
}

/* ==========================================================================
   View switching
   ========================================================================== */

function cacheElements() {
    els.authPanel = byId("auth-panel");
    els.appPanel = byId("app-panel");
    els.showLogin = byId("show-login");
    els.showRegister = byId("show-register");
    els.authMessage = byId("auth-message");

    els.loginForm = byId("login-form");
    els.loginUsername = byId("login-username");
    els.loginPassword = byId("login-password");
    els.loginSubmit = byId("login-submit");

    els.registerForm = byId("register-form");
    els.registerUsername = byId("register-username");
    els.registerEmail = byId("register-email");
    els.registerFullname = byId("register-fullname");
    els.registerPassword = byId("register-password");
    els.registerSubmit = byId("register-submit");

    els.navUser = byId("nav-user");
    els.navAvatar = byId("nav-avatar");
    els.navUsername = byId("nav-username");
    els.logoutButton = byId("logout-button");

    els.feedSection = byId("feed-section");
    els.feedTitle = byId("feed-title");
    els.feedSubtitle = byId("feed-subtitle");
    els.filterForm = byId("filter-form");
    els.tagFilter = byId("tag-filter");
    els.clearFilter = byId("clear-filter");
    els.feedStatus = byId("feed-status");
    els.postList = byId("post-list");
    els.feedEmpty = byId("feed-empty");
    els.feedEmptyTitle = byId("feed-empty-title");
    els.feedEmptyText = byId("feed-empty-text");

    els.detailPanel = byId("detail-panel");
    els.detailBack = byId("detail-back");
    els.detailActions = byId("detail-actions");
    els.detailStatus = byId("detail-status");
    els.postView = byId("post-view");
    els.detailTitle = byId("detail-title");
    els.detailMeta = byId("detail-meta");
    els.detailContent = byId("detail-content");
    els.detailTags = byId("detail-tags");

    els.editPostForm = byId("edit-post-form");
    els.editPostError = byId("edit-post-error");
    els.editTitle = byId("edit-title");
    els.editContent = byId("edit-content");
    els.editTags = byId("edit-tags");
    els.editSubmit = byId("edit-submit");
    els.cancelEdit = byId("cancel-edit");
    els.editPostButton = byId("edit-post-button");
    els.deletePostButton = byId("delete-post-button");

    els.commentsSection = byId("comments-section");
    els.commentCount = byId("comment-count");
    els.commentsEmpty = byId("comments-empty");
    els.commentList = byId("comment-list");
    els.commentForm = byId("comment-form");
    els.commentContent = byId("comment-content");
    els.commentSubmit = byId("comment-submit");
    els.commentError = byId("comment-error");

    els.createPostForm = byId("create-post-form");
    els.createPostError = byId("create-post-error");
    els.postTitle = byId("post-title");
    els.postContent = byId("post-content");
    els.postTags = byId("post-tags");
    els.createSubmit = byId("create-submit");

    els.profileForm = byId("profile-form");
    els.profileError = byId("profile-error");
    els.profileStatus = byId("profile-status");
    els.profileFullname = byId("profile-fullname");
    els.profileBio = byId("profile-bio");
    els.profileSubmit = byId("profile-submit");
    els.profileUsername = byId("profile-username");
    els.profileEmail = byId("profile-email");
}

function updateNavUser(user) {
    const authenticated = Boolean(user && user.username);

    els.navUser.hidden = !authenticated;
    els.logoutButton.hidden = !authenticated;

    if (authenticated) {
        setText(els.navUsername, user.username);
        setText(els.navAvatar, initial(user.username));
    }
}

function switchAuthMode(mode, { focus = true } = {}) {
    const showLoginForm = mode === "login";

    els.loginForm.hidden = !showLoginForm;
    els.registerForm.hidden = showLoginForm;

    els.showLogin.classList.toggle("is-active", showLoginForm);
    els.showRegister.classList.toggle("is-active", !showLoginForm);
    els.showLogin.setAttribute("aria-pressed", String(showLoginForm));
    els.showRegister.setAttribute("aria-pressed", String(!showLoginForm));

    setAlert(els.authMessage, "");

    if (focus) {
        const firstField = showLoginForm ? els.loginUsername : els.registerUsername;
        firstField.focus();
    }
}

function showAuthPanel(message = "", type = "error") {
    els.authPanel.hidden = false;
    els.appPanel.hidden = true;
    updateNavUser(null);
    switchAuthMode("login", { focus: false });
    setAlert(els.authMessage, message, type);
}

function resetAppState() {
    state.currentUser = null;
    state.posts = [];
    state.selectedPostId = null;
    state.selectedPost = null;
    state.isEditing = false;
    state.filterTag = "";

    els.postList.replaceChildren();
    els.feedEmpty.hidden = true;
    setStatus(els.feedStatus, "");
    setText(els.feedTitle, "Latest posts");
    setText(els.feedSubtitle, "Fresh writing and updates from the community.");
    els.tagFilter.value = "";
    els.clearFilter.hidden = true;

    els.detailPanel.hidden = true;
    els.editPostForm.hidden = true;
    els.commentsSection.hidden = false;
    els.commentList.replaceChildren();
    setText(els.commentCount, "0");
    els.commentsEmpty.hidden = true;
    setStatus(els.detailStatus, "");
    setAlert(els.editPostError, "");
    setAlert(els.commentError, "");
    els.commentForm.reset();

    els.createPostForm.reset();
    setAlert(els.createPostError, "");

    els.profileForm.reset();
    setAlert(els.profileError, "");
    setStatus(els.profileStatus, "");
    setText(els.profileUsername, "");
    setText(els.profileEmail, "");

    document.title = "Demo Blog";
}

function enterApp(user) {
    state.currentUser = user;

    els.authPanel.hidden = true;
    els.appPanel.hidden = false;

    updateNavUser(user);
    setText(els.profileUsername, user.username);
    setText(els.profileEmail, user.email);
    els.tagFilter.value = state.filterTag;

    // Both loaders update their own status areas, so they do not need to block
    // the login form while the first feed request is in flight.
    loadFeed();
    loadProfile();
}

function handleSessionExpired() {
    const hadToken = Boolean(state.token);

    clearToken();
    resetAppState();
    showAuthPanel(hadToken ? "Your session has expired. Please sign in again." : "");
}

function handleLogout() {
    clearToken();
    resetAppState();
    els.loginForm.reset();
    els.registerForm.reset();
    showAuthPanel("You have been logged out.", "success");
    els.loginUsername.focus();
}

/* ==========================================================================
   Authentication
   ========================================================================== */

async function handleLogin(event) {
    event.preventDefault();

    const username = els.loginUsername.value.trim();
    const password = els.loginPassword.value;

    if (!username || !password) {
        setAlert(els.authMessage, "Enter your username and password.");
        return;
    }

    setAlert(els.authMessage, "");
    setBusy(els.loginSubmit, true, "Signing in…");

    try {
        const candidateToken = makeBasicToken(username, password);

        // Verify the credentials before storing them. This call uses the
        // candidate token instead of whatever token (if any) is already stored.
        const user = await apiFetch("/api/auth/me", {
            token: candidateToken,
            skipAuthReset: true,
        });

        storeToken(candidateToken);
        els.loginForm.reset();
        enterApp(user);
    } catch (error) {
        const message = error.status === 401 ? "Invalid username or password." : error.message;
        setAlert(els.authMessage, message);
    } finally {
        setBusy(els.loginSubmit, false);
    }
}

async function handleRegister(event) {
    event.preventDefault();

    const payload = {
        username: els.registerUsername.value.trim(),
        email: els.registerEmail.value.trim(),
        fullName: els.registerFullname.value.trim(),
        password: els.registerPassword.value,
    };

    if (!payload.username || !payload.email || !payload.fullName || !payload.password) {
        setAlert(els.authMessage, "Please fill in every field.");
        return;
    }

    setAlert(els.authMessage, "");
    setBusy(els.registerSubmit, true, "Creating account…");

    try {
        // Registration is public, so send no Authorization header.
        await apiFetch("/api/auth/register", {
            method: "POST",
            token: null,
            skipAuthReset: true,
            body: JSON.stringify(payload),
        });

        // The API returns 201 without signing the user in; verify the same
        // credentials and continue straight into the app.
        const candidateToken = makeBasicToken(payload.username, payload.password);
        const user = await apiFetch("/api/auth/me", {
            token: candidateToken,
            skipAuthReset: true,
        });

        storeToken(candidateToken);
        els.registerForm.reset();
        enterApp(user);
    } catch (error) {
        const message = error.status === 409
            ? "That username or email is already registered."
            : error.message;
        setAlert(els.authMessage, message);
    } finally {
        setBusy(els.registerSubmit, false);
    }
}

async function restoreSession() {
    if (!state.token) {
        showAuthPanel();
        return;
    }

    try {
        const user = await apiFetch("/api/auth/me");
        enterApp(user);
    } catch (error) {
        // A 401 is handled by apiFetch, which has already reset the view.
        if (error.status !== 401) {
            showAuthPanel(error.message);
        }
    }
}

/* ==========================================================================
   Feed
   ========================================================================== */

async function loadFeed() {
    setStatus(els.feedStatus, "Loading posts…");

    try {
        const path = state.filterTag
            ? `/api/posts?tag=${encodeURIComponent(state.filterTag)}`
            : "/api/posts";

        const posts = await apiFetch(path);
        state.posts = Array.isArray(posts) ? posts : [];
        renderFeed();
        setStatus(els.feedStatus, "");
    } catch (error) {
        if (error.status === 401) {
            return;
        }

        state.posts = [];
        renderFeed();
        setStatus(els.feedStatus, error.message, true);
    }
}

function renderFeed() {
    const posts = state.posts;
    const hasPosts = posts.length > 0;
    const filtering = Boolean(state.filterTag);

    setText(els.feedTitle, filtering ? `Posts tagged “${state.filterTag}”` : "Latest posts");
    setText(
        els.feedSubtitle,
        filtering
            ? "Showing posts that carry this tag."
            : "Fresh writing and updates from the community."
    );

    els.clearFilter.hidden = !filtering;
    els.feedEmpty.hidden = hasPosts;
    els.postList.replaceChildren();

    if (!hasPosts) {
        setText(els.feedEmptyTitle, filtering ? "No posts with this tag" : "No posts yet");
        setText(
            els.feedEmptyText,
            filtering
                ? `Nothing has been tagged “${state.filterTag}” yet. Try another tag or clear the filter.`
                : "The blog is quiet for now. Write the first post."
        );
        return;
    }

    for (const post of posts) {
        els.postList.append(createPostCard(post));
    }
}

function createPostCard(post) {
    const article = document.createElement("article");
    article.className = "card post-card";

    const title = document.createElement("h2");
    title.className = "post-card__title";

    const titleButton = document.createElement("button");
    titleButton.type = "button";
    titleButton.className = "link-button post-card__title-link";
    titleButton.textContent = post.title || "(untitled)";
    titleButton.addEventListener("click", () => loadPost(post.id));
    title.append(titleButton);
    article.append(title);

    const meta = document.createElement("p");
    meta.className = "post-meta";
    meta.append(
        createAvatar(post.author),
        createAuthorSpan(post.author),
        createSeparator(),
        createTime(post.createdAt)
    );
    article.append(meta);

    const tags = document.createElement("div");
    tags.className = "tag-list post-card__tags";
    renderTagList(tags, post.tags);
    if (!tags.hidden) {
        article.append(tags);
    }

    const more = document.createElement("button");
    more.type = "button";
    more.className = "link-button post-card__more";
    more.textContent = "Read post →";
    more.addEventListener("click", () => loadPost(post.id));
    article.append(more);

    return article;
}

function applyTagFilter(tag) {
    const cleanTag = String(tag || "").trim();

    state.filterTag = cleanTag;
    els.tagFilter.value = cleanTag;
    loadFeed();
    scrollToElement(els.feedSection);
}

/* ==========================================================================
   Rendering helpers shared by feed, detail, and comments
   ========================================================================== */

function createAvatar(name, small = false) {
    const span = document.createElement("span");
    span.className = small ? "avatar avatar--sm" : "avatar";
    span.setAttribute("aria-hidden", "true");
    span.textContent = initial(name);
    return span;
}

function createAuthorSpan(author) {
    const span = document.createElement("span");
    span.className = "post-meta__author";
    span.textContent = author || "unknown";
    return span;
}

function createSeparator() {
    const span = document.createElement("span");
    span.className = "post-meta__sep";
    span.setAttribute("aria-hidden", "true");
    span.textContent = "·";
    return span;
}

function createTime(value) {
    const time = document.createElement("time");
    if (value) {
        time.dateTime = String(value);
    }
    time.textContent = formatDate(value);
    return time;
}

function createCommentTime(value) {
    const time = createTime(value);
    time.className = "comment__time";
    return time;
}

/**
 * Fills a tag container with clickable tag pills. All user data goes through
 * textContent, never innerHTML.
 */
function renderTagList(container, tags) {
    const list = Array.isArray(tags) ? tags : [];
    container.replaceChildren();

    if (!list.length) {
        container.hidden = true;
        return;
    }

    container.hidden = false;

    const label = document.createElement("span");
    label.className = "tag-label";
    label.textContent = "Tags";
    container.append(label);

    for (const tag of list) {
        const tagName = String(tag);
        const button = document.createElement("button");
        button.type = "button";
        button.className = "tag-pill tag-button";
        button.textContent = tagName;
        button.setAttribute("aria-label", `Filter posts by tag ${tagName}`);
        button.addEventListener("click", () => applyTagFilter(tagName));
        container.append(button);
    }
}

function isCurrentUserAuthor(author) {
    return Boolean(
        state.currentUser &&
        state.currentUser.username &&
        author === state.currentUser.username
    );
}

/* ==========================================================================
   Post detail, create, edit, and delete
   ========================================================================== */

async function loadPost(id, { scroll = true } = {}) {
    state.selectedPostId = id;
    state.selectedPost = null;
    state.isEditing = false;

    els.detailPanel.hidden = false;
    els.postView.hidden = false;
    els.editPostForm.hidden = true;
    els.commentsSection.hidden = false;
    els.detailActions.hidden = true;
    setAlert(els.editPostError, "");
    setStatus(els.detailStatus, "Loading post…");

    if (scroll) {
        scrollToElement(els.detailPanel);
    }

    try {
        const post = await apiFetch(`/api/posts/${id}`);
        state.selectedPost = post;
        renderDetail(post);
        setStatus(els.detailStatus, "");

        if (scroll) {
            els.detailTitle.focus({ preventScroll: true });
        }
    } catch (error) {
        if (error.status === 401) {
            return;
        }

        state.selectedPost = null;
        els.postView.hidden = true;
        els.editPostForm.hidden = true;
        els.commentsSection.hidden = true;
        els.detailActions.hidden = true;
        setStatus(els.detailStatus, error.message, true);
    }
}

function renderDetail(post) {
    setText(els.detailTitle, post.title || "(untitled)");

    els.detailMeta.replaceChildren(
        createAvatar(post.author),
        createAuthorSpan(post.author),
        createSeparator(),
        createTime(post.createdAt)
    );

    setText(els.detailContent, post.content || "");
    renderTagList(els.detailTags, post.tags);

    els.detailActions.hidden = !isCurrentUserAuthor(post.author);
    els.postView.hidden = false;
    els.editPostForm.hidden = true;
    els.commentsSection.hidden = false;

    renderComments(post.comments);
    document.title = `${post.title || "Post"} · Demo Blog`;
}

function closeDetail({ scroll = true } = {}) {
    state.selectedPostId = null;
    state.selectedPost = null;
    state.isEditing = false;

    els.detailPanel.hidden = true;
    els.editPostForm.hidden = true;
    els.commentForm.reset();
    setAlert(els.commentError, "");
    setStatus(els.detailStatus, "");
    document.title = "Demo Blog";

    if (scroll) {
        scrollToElement(els.feedSection);
    }
}

function startEditing() {
    const post = state.selectedPost;
    if (!post) {
        return;
    }

    state.isEditing = true;
    els.editTitle.value = post.title || "";
    els.editContent.value = post.content || "";
    els.editTags.value = (Array.isArray(post.tags) ? post.tags : []).join(", ");
    setAlert(els.editPostError, "");

    els.postView.hidden = true;
    els.editPostForm.hidden = false;
    els.detailActions.hidden = true;
    els.editTitle.focus();
}

function cancelEditing() {
    state.isEditing = false;
    els.editPostForm.hidden = true;
    els.postView.hidden = false;
    setAlert(els.editPostError, "");
    els.detailActions.hidden = !isCurrentUserAuthor(state.selectedPost && state.selectedPost.author);
}

async function handleCreatePost(event) {
    event.preventDefault();

    const title = els.postTitle.value.trim();
    const content = els.postContent.value;
    const tags = els.postTags.value.trim();

    if (!title || !content.trim()) {
        setAlert(els.createPostError, "Title and content are required.");
        return;
    }

    setAlert(els.createPostError, "");
    setBusy(els.createSubmit, true, "Publishing…");

    try {
        const created = await apiFetch("/api/posts", {
            method: "POST",
            body: JSON.stringify({ title, content, tags }),
        });

        els.createPostForm.reset();
        await loadFeed();

        if (created && created.id != null) {
            await loadPost(created.id);
        }
    } catch (error) {
        setAlert(els.createPostError, error.message);
    } finally {
        setBusy(els.createSubmit, false);
    }
}

async function handleEditSubmit(event) {
    event.preventDefault();

    const post = state.selectedPost;
    if (!post) {
        return;
    }

    const title = els.editTitle.value.trim();
    const content = els.editContent.value;
    const tags = els.editTags.value.trim();

    if (!title || !content.trim()) {
        setAlert(els.editPostError, "Title and content are required.");
        return;
    }

    setAlert(els.editPostError, "");
    setBusy(els.editSubmit, true, "Saving…");

    try {
        const updated = await apiFetch(`/api/posts/${post.id}`, {
            method: "PUT",
            body: JSON.stringify({ title, content, tags }),
        });

        state.selectedPost = updated;
        state.isEditing = false;
        renderDetail(updated);
        await loadFeed();
    } catch (error) {
        setAlert(els.editPostError, error.message);
    } finally {
        setBusy(els.editSubmit, false);
    }
}

async function handleDeletePost() {
    const post = state.selectedPost;
    if (!post) {
        return;
    }

    if (!window.confirm(`Delete “${post.title}”? This cannot be undone.`)) {
        return;
    }

    setBusy(els.deletePostButton, true, "Deleting…");

    try {
        await apiFetch(`/api/posts/${post.id}`, { method: "DELETE" });
        closeDetail({ scroll: false });
        await loadFeed();
        scrollToElement(els.feedSection);
    } catch (error) {
        if (error.status !== 401) {
            setStatus(els.detailStatus, error.message, true);
        }
    } finally {
        setBusy(els.deletePostButton, false);
    }
}

/* ==========================================================================
   Comments
   ========================================================================== */

function renderComments(comments) {
    const list = Array.isArray(comments) ? comments : [];

    setText(els.commentCount, String(list.length));
    els.commentsEmpty.hidden = list.length > 0;
    els.commentList.replaceChildren();

    for (const comment of list) {
        els.commentList.append(createComment(comment));
    }
}

function createComment(comment) {
    const item = document.createElement("li");
    item.className = "comment";

    const header = document.createElement("div");
    header.className = "comment__header";
    header.append(
        createAvatar(comment.author, true),
        createAuthorSpan(comment.author),
        createCommentTime(comment.createdAt)
    );

    if (isCurrentUserAuthor(comment.author)) {
        const deleteButton = document.createElement("button");
        deleteButton.type = "button";
        deleteButton.className = "btn btn-danger btn-sm comment__delete";
        deleteButton.textContent = "Delete";
        deleteButton.setAttribute("aria-label", `Delete comment by ${comment.author}`);
        deleteButton.addEventListener("click", () => deleteComment(comment.id));
        header.append(deleteButton);
    }

    const content = document.createElement("p");
    content.className = "comment__content";
    content.textContent = comment.content || "";

    item.append(header, content);
    return item;
}

async function handleCommentSubmit(event) {
    event.preventDefault();

    const post = state.selectedPost;
    if (!post) {
        return;
    }

    const content = els.commentContent.value.trim();
    if (!content) {
        setAlert(els.commentError, "Write a comment first.");
        return;
    }

    setAlert(els.commentError, "");
    setBusy(els.commentSubmit, true, "Posting…");

    try {
        await apiFetch(`/api/posts/${post.id}/comments`, {
            method: "POST",
            body: JSON.stringify({ content }),
        });

        els.commentForm.reset();
        await loadPost(post.id, { scroll: false });
    } catch (error) {
        setAlert(els.commentError, error.message);
    } finally {
        setBusy(els.commentSubmit, false);
    }
}

async function deleteComment(commentId) {
    const post = state.selectedPost;
    if (!post || !window.confirm("Delete this comment?")) {
        return;
    }

    try {
        await apiFetch(`/api/posts/${post.id}/comments/${commentId}`, { method: "DELETE" });
        await loadPost(post.id, { scroll: false });
    } catch (error) {
        if (error.status !== 401) {
            setStatus(els.detailStatus, error.message, true);
        }
    }
}

/* ==========================================================================
   Profile
   ========================================================================== */

async function loadProfile() {
    setAlert(els.profileError, "");
    setStatus(els.profileStatus, "");

    try {
        const profile = await apiFetch("/api/profile");
        const fullName = (profile && profile.fullName) || (state.currentUser && state.currentUser.fullName) || "";
        const bio = (profile && profile.bio) || (state.currentUser && state.currentUser.bio) || "";

        els.profileFullname.value = fullName;
        els.profileBio.value = bio;
    } catch (error) {
        if (error.status === 401) {
            return;
        }

        // A missing profile is not fatal; fall back to the account data.
        if (error.status !== 404) {
            setAlert(els.profileError, error.message);
        }

        els.profileFullname.value = (state.currentUser && state.currentUser.fullName) || "";
        els.profileBio.value = (state.currentUser && state.currentUser.bio) || "";
    }
}

async function handleProfileSubmit(event) {
    event.preventDefault();

    const fullName = els.profileFullname.value.trim();
    const bio = els.profileBio.value.trim();

    if (!fullName) {
        setAlert(els.profileError, "Full name is required.");
        return;
    }

    setAlert(els.profileError, "");
    setStatus(els.profileStatus, "");
    setBusy(els.profileSubmit, true, "Saving…");

    try {
        const saved = await apiFetch("/api/profile", {
            method: "PUT",
            body: JSON.stringify({ fullName, bio }),
        });

        const savedFullName = (saved && saved.fullName) || fullName;
        const savedBio = (saved && saved.bio) || bio;

        state.currentUser = { ...state.currentUser, fullName: savedFullName, bio: savedBio };
        els.profileFullname.value = savedFullName;
        els.profileBio.value = savedBio;
        setStatus(els.profileStatus, "Profile updated.");
    } catch (error) {
        setAlert(els.profileError, error.message);
    } finally {
        setBusy(els.profileSubmit, false);
    }
}

/* ==========================================================================
   Event wiring
   ========================================================================== */

function initPasswordToggles() {
    const buttons = document.querySelectorAll("[data-toggle-password]");

    for (const button of buttons) {
        button.addEventListener("click", () => {
            const input = byId(button.dataset.togglePassword);
            if (!input) {
                return;
            }

            const wasHidden = input.type === "password";
            input.type = wasHidden ? "text" : "password";
            button.textContent = wasHidden ? "Hide" : "Show";
            button.setAttribute("aria-pressed", String(wasHidden));
            button.setAttribute("aria-label", wasHidden ? "Hide password" : "Show password");
        });
    }
}

function bindEvents() {
    els.showLogin.addEventListener("click", () => switchAuthMode("login"));
    els.showRegister.addEventListener("click", () => switchAuthMode("register"));

    els.loginForm.addEventListener("submit", handleLogin);
    els.registerForm.addEventListener("submit", handleRegister);
    els.logoutButton.addEventListener("click", handleLogout);

    els.filterForm.addEventListener("submit", (event) => {
        event.preventDefault();
        applyTagFilter(els.tagFilter.value);
    });

    els.clearFilter.addEventListener("click", () => {
        els.tagFilter.value = "";
        applyTagFilter("");
    });

    els.detailBack.addEventListener("click", () => closeDetail());
    els.editPostButton.addEventListener("click", startEditing);
    els.cancelEdit.addEventListener("click", cancelEditing);
    els.editPostForm.addEventListener("submit", handleEditSubmit);
    els.deletePostButton.addEventListener("click", handleDeletePost);
    els.commentForm.addEventListener("submit", handleCommentSubmit);

    els.createPostForm.addEventListener("submit", handleCreatePost);
    els.profileForm.addEventListener("submit", handleProfileSubmit);
}

function init() {
    cacheElements();
    initPasswordToggles();
    bindEvents();
    switchAuthMode("login", { focus: false });
    restoreSession();
}

if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
} else {
    init();
}
