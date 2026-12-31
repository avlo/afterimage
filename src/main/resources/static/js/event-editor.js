(() => {
  const editor = document.querySelector("[data-editor]");
  const type = editor.dataset.editor;
  const endpoints = {
    formula: ["formulas", "generic-badge-definitions"],
    curated: ["curated-formulas", "formulas"],
    reputation: ["reputation-definitions", "curated-formulas"]
  };
  const [resource, dependency] = endpoints[type];
  const byId = id => document.getElementById(id);
  const api = new URL(editor.dataset.api, window.location.href);
  const element = (tag, text) => {
    const node = document.createElement(tag);
    if (text !== undefined) node.textContent = text;
    return node;
  };
  const endpoint = path => new URL(path, api);
  const selected = () => [...editor.querySelectorAll('input[name="dependency"]:checked')];

  async function request(url, options) {
    const response = await fetch(url, options);
    const body = await response.json();
    if (!response.ok) throw new Error(body.detail || body.message || `Request failed (${response.status})`);
    return body;
  }

  const post = (url, data) => request(url, {
    method: "POST",
    headers: {"Content-Type": "application/json"},
    body: JSON.stringify(data)
  });

  function signer() {
    if (!window.nostr?.signEvent || !window.nostr?.getPublicKey) {
      throw new Error("Enable a Nostr browser signer to submit events.");
    }
    return window.nostr;
  }

  async function curate(data) {
    const nostr = signer();
    if (!window.crypto?.subtle) throw new Error("Curating requires HTTPS or localhost.");
    const url = endpoint("curated-formulas");
    const body = JSON.stringify(data);
    const hex = bytes => Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");
    const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(body));
    const nonce = hex(crypto.getRandomValues(new Uint8Array(16)));
    const auth = await nostr.signEvent({
      pubkey: await nostr.getPublicKey(),
      kind: 27235,
      created_at: Math.floor(Date.now() / 1000),
      tags: [["u", url.href], ["method", "POST"], ["payload", hex(new Uint8Array(digest))], ["nonce", nonce]],
      content: ""
    });
    const encoded = btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(auth))));
    return request(url, {
      method: "POST",
      headers: {"Content-Type": "application/json", "Authorization": `Nostr ${encoded}`},
      body
    });
  }

  function formulaCard(event, curated) {
    const addressTag = event.tags.find(tag => tag[0] === "a");
    const [, creator, identifier] = addressTag?.[1]?.match(/^[^:]+:([^:]+):(.*)$/) || [];
    const fields = curated ? [
      ["Curated Formula", event.content],
      ["Formula Creator PubKey", creator || "unknown"],
      ["Formula Event Id", event.tags.find(tag => tag[0] === "e")?.[1] || "unknown"],
      ["Source Relay", event.tags.find(tag => tag[0] === "r")?.[1] || "unknown"]
    ] : [
      ["Formula Creator PubKey", event.pubkey],
      ["Defn Creator PubKey", creator || "unknown"],
      ["Badge Defn UUID", identifier ?? "unknown"],
      ["Formula", event.content],
      ["Source Relay", addressTag?.[2] || "unknown"]
    ];
    return {heading: curated ? identifier : undefined, summary: eventSummary(fields)};
  }

  function eventSummary(fields) {
    const summary = element("dl");
    summary.className = "event-summary";
    for (const [label, value] of fields) {
      summary.append(element("dt", `${label}:`), element("dd", value));
    }
    return summary;
  }

  function render(target, candidates, choices, retain = new Set()) {
    const cardResource = choices ? dependency : resource;
    target.replaceChildren();
    if (!candidates.length) target.append(element("p", "No events found."));
    for (const candidate of candidates) {
      const {event, relayUrl, local, locallyCurated} = candidate;
      const card = cardResource === "formulas" || cardResource === "curated-formulas"
        ? formulaCard(event, cardResource === "curated-formulas")
        : null;
      const heading = card?.heading || event.tags.find(tag => tag[0] === "d")?.[1] || event.id;
      const row = element("div");
      row.className = "well well-sm";
      const selection = {id: event.id, relayUrl: local ? null : relayUrl};
      if (choices && (type !== "reputation" || locallyCurated)) {
        const label = element("label");
        const input = element("input");
        input.type = type === "reputation" ? "checkbox" : "radio";
        input.name = "dependency";
        input.value = event.id;
        input.checked = retain.has(event.id);
        input.selection = selection;
        label.append(input, document.createTextNode(` ${heading}`));
        row.append(label);
      } else {
        row.append(element("strong", heading));
      }
      if (card) {
        row.append(card.summary);
      } else if (type === "reputation" && !choices) {
        const creator = event.tags.find(tag => tag[0] === "p")?.[1] || "unknown";
        row.append(eventSummary([["Rep Defn Creator PubKey", creator]]));
      } else {
        row.append(element("p", relayUrl ? `${local ? "Local" : "Remote"}: ${relayUrl}` : "Local"));
      }
      if (choices && type === "reputation" && !locallyCurated) {
        const button = element("button", "Curate locally");
        button.type = "button";
        button.className = "btn btn-default";
        button.addEventListener("click", () => action(button, async () => {
          const created = await curate({curatedFormula: selection});
          await refresh(new Set([...selected().map(choice => choice.value), created.id]));
          byId("status").textContent = "Local curation is ready and selected.";
        }));
        row.append(button);
      }
      const details = element("details");
      details.append(element("summary", "Event details"),
        element("pre", JSON.stringify(GenericEventRecord.fromObject(event).toObject(), null, 2)));
      row.append(details);
      target.append(row);
    }
  }

  async function refresh(retain) {
    const [existing, dependencies] = await Promise.all([
      request(endpoint(resource)),
      request(endpoint(dependency))
    ]);
    render(byId("existing"), existing, false);
    render(byId("dependencies"), dependencies, true, retain);
  }

  async function action(button, run, status = byId("status")) {
    button.disabled = true;
    status.textContent = "Working…";
    try {
      await run();
    } catch (error) {
      status.textContent = error.message;
    } finally {
      button.disabled = false;
    }
  }

  byId("search").addEventListener("click", () => action(byId("search"), async () => {
    const url = endpoint(`${dependency}/search`);
    const relays = [...byId("relays").querySelectorAll(":checked")];
    if (!relays.length || relays.length > 5) throw new Error("Select one to five relays.");
    relays.forEach(input => url.searchParams.append("relay", input.value));
    const results = await request(url);
    render(byId("remote"), results.events, true);
    const errors = Object.entries(results.errors).map(([relay, error]) => `${relay}: ${error}`);
    byId("search-status").textContent = errors.length ? errors.join("; ") : `${results.events.length} event(s) found.`;
  }, byId("search-status")));

  byId("create").addEventListener("submit", event => {
    event.preventDefault();
    action(event.submitter || byId("create").querySelector('[type="submit"]'), async () => {
      const choices = selected();
      if (!choices.length) throw new Error("Select a dependency first.");
      let result;
      if (type === "curated") {
        result = await curate({formula: choices[0].selection});
      } else {
        const nostr = signer();
        const draft = {pubkey: await nostr.getPublicKey(), identifier: byId("identifier").value.trim()};
        if (type === "formula") {
          draft.formula = byId("formula").value.trim();
          draft.badge = choices[0].selection;
        } else {
          draft.curatedFormulaIds = choices.map(choice => choice.value);
        }
        const unsigned = await post(endpoint(`${resource}/prepare`), draft);
        const signed = await nostr.signEvent(unsigned);
        result = await post(endpoint(resource), {draft, event: signed});
      }
      await refresh();
      byId("status").textContent = `Event accepted: ${result.id}`;
    });
  });

  refresh().catch(error => { byId("status").textContent = error.message; });
  request(endpoint("search-relays")).then(relays => {
    for (const relay of relays) {
      const label = element("label");
      const input = element("input");
      input.type = "checkbox";
      input.value = relay;
      label.append(input, document.createTextNode(` ${relay}`));
      byId("relays").append(label, element("br"));
    }
    byId("search").disabled = !relays.length;
    if (!relays.length) byId("search-status").textContent = "No permitted search relays are available.";
  }).catch(error => { byId("search-status").textContent = error.message; });
})();
