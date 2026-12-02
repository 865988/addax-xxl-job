export function formatDateTime(value?: string | null): string {
  if (!value) return '-'
  return value.replace('T', ' ').split('.')[0]
}

export function hasSchemaSupport(dbType?: string | null): boolean {
  if (!dbType) return false
  const lower = dbType.toLowerCase()
  return lower === 'oracle' || lower === 'postgresql'
}
