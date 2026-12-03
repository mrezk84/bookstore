/** Entero positivo de la URL, o null si no es válido. */
export function positiveInt(value: string | null | undefined): number | null {
  const number = Number(value);
  return Number.isSafeInteger(number) && number > 0 ? number : null;
}

export function pageParam(value: string | null | undefined): number {
  return Math.min(positiveInt(value) ?? 0, 100_000);
}
