async function requestJson(url, options = {}) {
  const response = await fetch(url, options);
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }
  if (!response.ok) {
    throw new Error(data?.error || `Yêu cầu thất bại (HTTP ${response.status})`);
  }
  return data;
}

export function fetchHealth() {
  return requestJson("/api/health");
}

export function fetchStays({ petName = "", status = "" } = {}) {
  const params = new URLSearchParams();
  if (petName.trim() !== "") {
    params.set("petName", petName);
  }
  if (status !== "") {
    params.set("status", status);
  }
  const query = params.toString();
  return requestJson(query ? `/api/stays?${query}` : "/api/stays");
}

export function createStay(payload) {
  return requestJson("/api/stays", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
}

export function cancelStay(id) {
  return requestJson(`/api/stays/${id}/cancel`, { method: "POST" });
}

export function rescheduleStay(id, newDate) {
  return requestJson(`/api/stays/${id}/reschedule`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ newDate }),
  });
}

export function fetchRescheduleHistory(id) {
  return requestJson(`/api/stays/${id}/reschedules`);
}

export function completeStay(id, loyaltyCode) {
  const body = loyaltyCode && loyaltyCode.trim() !== "" ? { loyaltyCode } : {};
  return requestJson(`/api/stays/${id}/complete`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

export function fetchDailyReport(reportDate) {
  const params = new URLSearchParams();
  if (reportDate) {
    params.set("reportDate", reportDate);
  }
  return requestJson(`/api/reports/daily?${params.toString()}`);
}
