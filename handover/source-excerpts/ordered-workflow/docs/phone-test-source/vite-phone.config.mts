import base from "/workspace/ordered/artifacts/tradie-takeoff/vite.config.ts";

export default {
  ...base,
  plugins: [
    {
      name: "phone-workspace-navigation",
      enforce: "pre",
      transform(code: string, id: string) {
        if (id.endsWith("/src/App.tsx")) {
          return 'import { useHashLocation } from "wouter/use-hash-location";\n' +
            code.replace("<WouterRouter base=", "<WouterRouter hook={useHashLocation} base=");
        }
        if (id.endsWith("/src/pages/project-detail.tsx") || id.endsWith("/src/pages/plan-viewer.tsx")) {
          return code.replaceAll("window.location.search",
            '(window.location.hash.includes("?") ? window.location.hash.slice(window.location.hash.indexOf("?")) : window.location.search)');
        }
      },
    },
    ...base.plugins!,
  ],
  build: { ...base.build, outDir: "/workspace/sites/tradie-takeoff-phone-test/app-build" },
};
