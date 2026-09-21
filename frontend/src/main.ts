import { createApp } from "vue";
import ElementPlus from "element-plus";
import zhCn from "element-plus/es/locale/lang/zh-cn";
import "element-plus/dist/index.css";
import App from "./App.vue";
import hasPermi from "./directives/hasPermi";
import { router } from "./router";
import "./styles.css";
import "./styles/motion.css";

const app = createApp(App);
app.directive("hasPermi", hasPermi);
app.use(router).use(ElementPlus, { locale: zhCn }).mount("#app");
