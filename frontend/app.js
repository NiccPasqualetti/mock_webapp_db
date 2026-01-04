const API_BASE = "/api";
const INACTIVITY_MS = 2 * 60 * 1000;
const REFRESH_MS = 4 * 60 * 1000;

const loginSection = document.getElementById("login-section");
const passwordSection = document.getElementById("password-section");
const appSection = document.getElementById("app-section");
const loginForm = document.getElementById("login-form");
const passwordForm = document.getElementById("password-form");
const filterForm = document.getElementById("filter-form");
const logoutButton = document.getElementById("logout-button");
const customersContainer = document.getElementById("customers");
const loginError = document.getElementById("login-error");
const passwordError = document.getElementById("password-error");
const appError = document.getElementById("app-error");
const employeeName = document.getElementById("employee-name");
const employeeRole = document.getElementById("employee-role");

let session = {
  token: null,
  employee: null,
  mustChange: false,
  inactivityTimer: null,
  refreshTimer: null,
};

function setVisible(el, visible) {
  if (visible) {
    el.classList.remove("hidden");
  } else {
    el.classList.add("hidden");
  }
}

function clearErrors() {
  loginError.textContent = "";
  passwordError.textContent = "";
  appError.textContent = "";
}

function setSession(data) {
  session.token = data.token;
  session.employee = data.employee;
  session.mustChange = Boolean(data.mustChange);
  localStorage.setItem("token", session.token);
  localStorage.setItem("employee", JSON.stringify(session.employee));
  localStorage.setItem("mustChange", String(session.mustChange));
  updateUI();
}

function clearSession() {
  session.token = null;
  session.employee = null;
  session.mustChange = false;
  localStorage.removeItem("token");
  localStorage.removeItem("employee");
  localStorage.removeItem("mustChange");
  stopTimers();
  updateUI();
}

function updateUI() {
  clearErrors();
  const isLoggedIn = Boolean(session.token);
  setVisible(loginSection, !isLoggedIn);
  setVisible(passwordSection, isLoggedIn && session.mustChange);
  setVisible(appSection, isLoggedIn && !session.mustChange);

  if (isLoggedIn) {
    employeeName.textContent = `${session.employee.firstName} ${session.employee.lastName}`;
    employeeRole.textContent = session.employee.manager ? "Manager" : "Employee";
    startTimers();
  }
}

function startTimers() {
  resetInactivity();
  if (session.employee && session.employee.manager) {
    stopRefreshTimer();
    session.refreshTimer = setInterval(refreshToken, REFRESH_MS);
  }
}

function stopTimers() {
  stopRefreshTimer();
  if (session.inactivityTimer) {
    clearTimeout(session.inactivityTimer);
    session.inactivityTimer = null;
  }
}

function stopRefreshTimer() {
  if (session.refreshTimer) {
    clearInterval(session.refreshTimer);
    session.refreshTimer = null;
  }
}

function resetInactivity() {
  if (session.inactivityTimer) {
    clearTimeout(session.inactivityTimer);
  }
  session.inactivityTimer = setTimeout(() => {
    clearSession();
  }, INACTIVITY_MS);
}

async function apiFetch(path, options = {}) {
  const headers = options.headers || {};
  if (session.token) {
    headers.Authorization = `Bearer ${session.token}`;
  }
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new Error(body.error || "Request failed");
  }
  return response.json();
}

async function login(employeeId, password) {
  const data = await apiFetch("/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ employeeId: Number(employeeId), password }),
  });
  setSession(data);
  if (!data.mustChange) {
    await loadCustomers();
  }
}

async function changePassword(oldPassword, newPassword) {
  const data = await apiFetch("/auth/change-password", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ oldPassword, newPassword }),
  });
  session.mustChange = false;
  session.token = data.token;
  localStorage.setItem("token", session.token);
  localStorage.setItem("mustChange", "false");
  updateUI();
  await loadCustomers();
}

async function refreshToken() {
  try {
    const data = await apiFetch("/auth/refresh", { method: "POST" });
    session.token = data.token;
    localStorage.setItem("token", session.token);
  } catch (err) {
    clearSession();
  }
}

async function loadCustomers() {
  const name = document.getElementById("filter-name").value.trim();
  const city = document.getElementById("filter-city").value.trim();
  const country = document.getElementById("filter-country").value.trim();
  const params = new URLSearchParams();
  if (name) params.set("name", name);
  if (city) params.set("city", city);
  if (country) params.set("country", country);

  const data = await apiFetch(`/customers?${params.toString()}`);
  renderCustomers(data);
}

function renderCustomers(customers) {
  customersContainer.innerHTML = "";
  if (!customers.length) {
    customersContainer.innerHTML = "<p>No customers found.</p>";
    return;
  }
  customers.forEach((customer) => {
    const card = document.createElement("div");
    card.className = "customer-card";
    card.innerHTML = `
      <strong>${customer.firstName} ${customer.lastName}</strong><br />
      <span>${customer.company || ""}</span><br />
      <span>${customer.city || ""} ${customer.country || ""}</span><br />
      <span>${customer.email || ""}</span>
    `;
    customersContainer.appendChild(card);
  });
}

loginForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  clearErrors();
  try {
    await login(
      document.getElementById("employeeId").value,
      document.getElementById("password").value
    );
  } catch (err) {
    loginError.textContent = err.message;
  }
});

passwordForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  clearErrors();
  try {
    await changePassword(
      document.getElementById("oldPassword").value,
      document.getElementById("newPassword").value
    );
  } catch (err) {
    passwordError.textContent = err.message;
  }
});

filterForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  clearErrors();
  try {
    await loadCustomers();
  } catch (err) {
    appError.textContent = err.message;
  }
});

logoutButton.addEventListener("click", () => {
  clearSession();
});

["click", "mousemove", "keydown", "scroll", "touchstart"].forEach((event) => {
  document.addEventListener(event, () => {
    if (session.token) {
      resetInactivity();
    }
  });
});

function hydrateSession() {
  const token = localStorage.getItem("token");
  const employeeRaw = localStorage.getItem("employee");
  if (!token || !employeeRaw) {
    return;
  }
  session.token = token;
  session.employee = JSON.parse(employeeRaw);
  session.mustChange = localStorage.getItem("mustChange") === "true";
  updateUI();
  if (!session.mustChange) {
    loadCustomers().catch(() => {
      clearSession();
    });
  }
}

hydrateSession();
updateUI();
