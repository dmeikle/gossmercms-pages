import fs from 'node:fs';
import path from 'node:path';

export function writeAtomic(destination, html) {
    if (typeof html !== 'string' || !html.includes('<html')) {
        throw new Error('Refusing to write HTML that is not a complete document');
    }
    const directory = path.dirname(destination);
    fs.mkdirSync(directory, { recursive: true });
    const temporary = path.join(directory, `.${path.basename(destination)}.${process.pid}.${Date.now()}.tmp`);
    fs.writeFileSync(temporary, html, 'utf8');
    try {
        const written = fs.readFileSync(temporary, 'utf8');
        if (written !== html) {
            throw new Error('Temporary HTML did not match the generated document');
        }
        fs.renameSync(temporary, destination);
        fs.chmodSync(destination, 0o664);
    } catch (error) {
        fs.rmSync(temporary, { force: true });
        throw error;
    }
}
