import createClient from 'openapi-fetch';
import type { paths } from './generated/schema';

type ApiPaths = {
  [Path in keyof paths as Path extends `/api${infer Route}`
    ? Route
    : never]: paths[Path];
};

export const apiClient = createClient<ApiPaths>({ baseUrl: '/api' });