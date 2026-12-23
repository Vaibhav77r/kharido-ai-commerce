export default {
  server: {
    proxy: {
      "/api": "http://127.0.0.1:9432",
      "/updates": { target: "ws://127.0.0.1:9432", ws: true },
    },
  },
};
