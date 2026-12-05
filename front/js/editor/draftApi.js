async function request(url, method, data = undefined) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3000);

  try {
    const response = await fetch(url, {
      method,
      signal: controller.signal,
      cache: "no-cache",
      referrerPolicy: "no-referrer",
      mode: "same-origin",
      credentials: "same-origin",
      headers: {
        "Content-Type": "application/json"
      },
      body: data === undefined ? undefined : JSON.stringify(data)
    });

    const text = await response.text();
    let result = null;

    if (text) {
      try {
        result = JSON.parse(text);
      } catch {
        return {
          ok: false,
          status: response.status,
          data: null,
          reason: "invalid-response"
        };
      }
    }

    return {
      ok: response.ok,
      status: response.status,
      data: result
    };

  } catch (error) {
    return {
      ok: false,
      status: 0,
      data: null,
      reason: error.name === "AbortError"
        ? "timeout"
        : "network-error"
    };
  } finally {
    clearTimeout(timer);
  }
}

export const draftApi = {
  get(url) {
    return request(url, "GET");
  },

  put(url, data) {
    return request(url, "PUT", data);
  },

  post(url, data) {
    return request(url, "POST", data);
  },

  delete(url) {
    return request(url, "DELETE");
  }
};
