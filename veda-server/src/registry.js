const phoneRegex = /^(?:\+?250|0)?(7[2389]\d{7})$/;

/** Normalises a number to local form (07XXXXXXXX), or null if it isn't a Rwandan mobile. */
export function toLocal(raw) {
  const m = phoneRegex.exec(String(raw).replace(/[^0-9+]/g, ''));
  return m ? '0' + m[1] : null;
}
