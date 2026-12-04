import { Migrator, type Migration, type MigrationResult } from 'kysely/migration';
import type { Database } from './database.js';
import * as m0001 from './migrations/0001_initial_schema.js';
import * as m0002 from './migrations/0002_progress_challenges.js';

/**
 * Migrations are registered explicitly (not discovered from the filesystem) so the same list
 * works under tsx in development and from compiled JavaScript in production.
 * Add new migrations here with a higher, never-reused prefix. Never edit an applied migration.
 */
const migrations: Record<string, Migration> = {
  '0001_initial_schema': m0001,
  '0002_progress_challenges': m0002,
};

export function createMigrator(db: Database): Migrator {
  return new Migrator({ db, provider: { getMigrations: async () => migrations } });
}

export async function migrateToLatest(db: Database): Promise<MigrationResult[]> {
  const { error, results } = await createMigrator(db).migrateToLatest();
  if (error) {
    const failed = results?.find((r) => r.status === 'Error');
    throw new Error(`Migration ${failed?.migrationName ?? '(unknown)'} failed: ${String(error)}`, { cause: error });
  }
  return results ?? [];
}

export const MIGRATION_NAMES = Object.keys(migrations);
