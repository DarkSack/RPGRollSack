export interface Place { world: string; box: number[] }
export function placeOf(js: unknown): Place | undefined;
export function placeKey(place: Place): string;
export function samePlace(a: Place, b: Place): boolean;
