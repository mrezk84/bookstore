import { Observable, catchError, map, of, startWith } from 'rxjs';
import { ApiError } from './api-error';

export interface Loadable<T> { loading: boolean; data?: T; error?: ApiError }

/** Convierte una petición en estados de carga, datos y error. */
export function toLoadable<T>(source: Observable<T>): Observable<Loadable<T>> {
  return source.pipe(
    map((data): Loadable<T> => ({ loading: false, data })),
    catchError((error: unknown) => of<Loadable<T>>({ loading: false, error: ApiError.from(error) })),
    startWith<Loadable<T>>({ loading: true }),
  );
}
