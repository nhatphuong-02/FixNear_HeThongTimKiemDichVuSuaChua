/* Read-only audit of production view access and resource reachability.
 * Run from any directory: node mobile/FixNear/tools/audit-ui-resources.cjs
 * Reports source references, not proof that a business flow passed an end-to-end test.
 */
const fs = require('node:fs');
const path = require('node:path');

const project = path.resolve(__dirname, '..');
const source = path.join(project, 'app/src');
const main = path.join(source, 'main');
function files(directory) {
    return fs.readdirSync(directory, { withFileTypes: true }).flatMap(entry => {
        const target = path.join(directory, entry.name);
        return entry.isDirectory() ? files(target) : [target];
    });
}
const read = file => fs.readFileSync(file, 'utf8');
const relative = file => path.relative(project, file).replaceAll('\\', '/');
const sources = files(source).filter(file => /\.(kt|java|xml)$/.test(file));
const layouts = sources.filter(file => file.endsWith('.xml') && /^layout(?:-.+)?$/.test(path.basename(path.dirname(file))));
const production = sources.filter(file => file.startsWith(main + path.sep) && file.endsWith('.kt'));
const code = sources.filter(file => /\.(kt|java)$/.test(file)).map(read).join('\n');
const classes = name => name.split('_').map(part => part[0].toUpperCase() + part.slice(1)).join('') + 'Binding';
const direct = new Set();
const edges = new Map();
for (const file of layouts) {
    const name = path.basename(file, '.xml');
    if (new RegExp(`\\b${classes(name)}\\b|\\bR\\.layout\\.${name}\\b`).test(code)) direct.add(name);
    edges.set(name, [...(edges.get(name) || []), ...[...read(file).matchAll(/@layout\/(\w+)/g)].map(match => match[1])]);
}
// Non-layout XML can reference layouts too (for example navigation destinations).
const nonLayouts = sources.filter(file => file.endsWith('.xml') && !layouts.includes(file));
for (const match of nonLayouts.map(read).join('\n').matchAll(/@layout\/(\w+)/g)) direct.add(match[1]);
const reachable = new Set();
function visit(name) {
    if (reachable.has(name)) return;
    reachable.add(name);
    for (const child of edges.get(name) || []) visit(child);
}
direct.forEach(visit);
const inventory = production.map(file => {
    const text = read(file);
    return {
        file: relative(file),
        bindings: [...new Set([...text.matchAll(/\b([A-Z]\w*Binding)\b/g)].map(match => match[1]))],
        recycler: /RecyclerView|ListAdapter|AsyncListDiffer/.test(text),
        apiClients: [...new Set([...text.matchAll(/RetrofitClient\.(\w+)/g)].map(match => match[1]))],
        manualLookup: /\bfindViewById\s*(?:<|\()/.test(text),
    };
});
const unused = layouts.filter(file => !reachable.has(path.basename(file, '.xml'))).map(relative);
const dynamicResourceLookup = production.filter(file => /\bgetIdentifier\s*\(/.test(read(file))).map(relative);
const report = {
    kotlinFiles: production.length,
    layoutFiles: layouts.length,
    manualViewLookups: inventory.filter(file => file.manualLookup).map(file => file.file),
    unusedLayouts: unused,
    dynamicResourceLookup,
    recyclerFiles: inventory.filter(file => file.recycler).map(file => file.file),
    inventory,
};
// --json writes only to the chosen report file; never deletes resources.
const index = process.argv.indexOf('--json');
if (index >= 0) fs.writeFileSync(path.resolve(process.argv[index + 1]), JSON.stringify(report, null, 2) + '\n');
console.log(JSON.stringify({
    kotlinFiles: report.kotlinFiles,
    layoutFiles: report.layoutFiles,
    recyclerFiles: report.recyclerFiles.length,
    manualViewLookups: report.manualViewLookups,
    unusedLayouts: report.unusedLayouts,
    dynamicResourceLookup,
}, null, 2));
if (report.manualViewLookups.length || unused.length || dynamicResourceLookup.length) process.exitCode = 1;
