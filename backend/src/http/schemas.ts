import { Type, type Static, type TSchema } from 'typebox';

export const ErrorEnvelopeSchema = Type.Object(
  {
    error: Type.Object({
      code: Type.String({ examples: ['VALIDATION_ERROR'] }),
      message: Type.String(),
      details: Type.Optional(
        Type.Array(Type.Object({ field: Type.Optional(Type.String()), message: Type.String() })),
      ),
    }),
    requestId: Type.String(),
  },
  { $id: 'ErrorEnvelope', description: 'Every non-2xx response uses this shape.' },
);

/** Standard error responses to attach to a route schema. */
export function errorResponses(...codes: number[]): Record<number, unknown> {
  return Object.fromEntries(codes.map((c) => [c, Type.Ref('ErrorEnvelope')]));
}

export const PageQuery = {
  page: Type.Optional(Type.Integer({ minimum: 1, default: 1 })),
  pageSize: Type.Optional(Type.Integer({ minimum: 1, maximum: 50, default: 20 })),
};

export function paged(item: TSchema) {
  return Type.Object({
    items: Type.Array(item),
    page: Type.Integer(),
    pageSize: Type.Integer(),
    total: Type.Integer(),
  });
}

export const Uuid = Type.String({ format: 'uuid' });
export type ErrorEnvelopeT = Static<typeof ErrorEnvelopeSchema>;
