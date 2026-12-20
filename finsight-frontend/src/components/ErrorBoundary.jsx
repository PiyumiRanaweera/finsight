import { Component } from "react";
import ErrorState from "./ErrorState";

/** Shows a message instead of a blank page when a page crashes or its code fails to download. */
export default class ErrorBoundary extends Component {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    return this.state.failed
      ? <ErrorState message="Something went wrong on this page." onRetry={() => window.location.reload()} />
      : this.props.children;
  }
}
