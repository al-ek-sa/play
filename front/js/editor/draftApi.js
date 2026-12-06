async function request(url, method, data = undefined) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 15000);

  try {
    const headers = { Accept: "application/json" };
    if (data !== undefined) headers["Content-Type"] = "application/json";

    const response = await fetch(url, {
      method,
      signal: controller.signal,
      cache: "no-store",
      credentials: "same-origin",
      headers,
      body: data === undefined ? undefined : JSON.stringify(data)
    });

    const text = await response.text();
    let result = null;

    if (text.trim()) {
      try {
        result = JSON.parse(text);
      } catch {
        return {
          ok: false,
          status: response.status,
          data: null,
          reason: "Сервер вернул ответ не в формате JSON"
        };
      }
    }

    return {
      ok: response.ok,
      status: response.status,
      data: result,
      reason: response.ok ? null : `HTTP ${response.status}`
    };
  } catch (error) {
    return {
      ok: false,
      status: 0,
      data: null,
      reason: error.name === "AbortError"
        ? "Превышено время ожидания ответа сервера"
        : error.message || "Ошибка сетевого запроса"
    };
  } finally {
    clearTimeout(timeout);
  }
}

export const draftApi = {
  get(url) {
    return request(url, "GET");
  },
  post(url, data) {
    return request(url, "POST", data);
  },
  delete(url) {
    return request(url, "DELETE");
  }
};
