import { checkSize } from "./book.mjs";
let connection;
function open() {
  return (connection ||= new Promise((resolve, reject) => {
    const req = indexedDB.open("kitchen-bridge-demo", 1);
    req.onupgradeneeded = () =>
      req.result.createObjectStore("recipes", { keyPath: "id" });
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  }));
}
async function run(key, change) {
  const db = await open();
  return new Promise((resolve, reject) => {
    const tx = db.transaction("recipes", change ? "readwrite" : "readonly");
    const os = tx.objectStore("recipes");
    const req = key ? os.get(key) : os.getAll();
    let result;
    req.onsuccess = () => {
      result = change ? change(os, req.result) : req.result;
    };
    tx.oncomplete = () => resolve(result);
    tx.onabort = () => reject(tx.error || new Error("Storage unavailable"));
  });
}
export const localBook = {
  list: () => run(),
  read: (id) => run(id),
  put(row, expected) {
    checkSize(row);
    return run(row.id, (os, current) => {
      if ((current?.currentVersionNo ?? 0) !== expected) return false;
      os.put(row);
      return true;
    });
  },
  remove: (id, expected) =>
    run(id, (os, current) => {
      if (!current || current.currentVersionNo !== expected) return false;
      os.delete(id);
      return true;
    }),
};
