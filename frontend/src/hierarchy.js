// Build manager-to-reports adjacency lists from the database response.
// Multiple roots are valid; cycles and their disconnected descendants are reported.
export function buildHierarchy(employees) {
  const children = new Map();
  const roots = [];
  const ids = new Set(employees.map(e => e.id));
  for (const employee of employees) {
    if (employee.managerId == null || !ids.has(employee.managerId)) roots.push(employee);
    else {
      if (!children.has(employee.managerId)) children.set(employee.managerId, []);
      children.get(employee.managerId).push(employee);
    }
  }
  const visited = new Set();
  const stack = [...roots];
  while (stack.length) {
    const employee = stack.pop();
    if (visited.has(employee.id)) continue;
    visited.add(employee.id);
    for (const child of children.get(employee.id) || []) stack.push(child);
  }
  return { children, roots, orphaned: employees.filter(e => !visited.has(e.id)) };
}
