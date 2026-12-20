import hotToast from "react-hot-toast";

// One shared id: a new message replaces the last one instead of stacking over the page
const options = { id: "message" };

export default {
  success: (text) => hotToast.success(text, options),
  error: (text) => hotToast.error(text, options),
  info: (text) => hotToast(text, options),
};
