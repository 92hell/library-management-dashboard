import { Component } from 'react';
import { useT } from '../i18n';

/** What a page shows instead of itself when it failed to render. */
function PageFailed() {
  const t = useT();
  return (
    <div role="alert" className="alert alert-danger">
      <h1 className="h4">{t('Something went wrong')}</h1>
      <p>{t('This page could not be shown. Reload it to try again; if that does not help, please tell the library.')}</p>
      <button type="button" className="btn btn-outline-danger" onClick={() => window.location.reload()}>
        {t('Reload page')}
      </button>
    </div>
  );
}

/**
 * Catches an error thrown while rendering a page, so one broken page shows a message (in the
 * reader's language) with a reload button instead of unmounting the whole app into a blank screen.
 * Layout keys it by the address, so going to another page starts afresh.
 */
export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { failed: false };
  }

  static getDerivedStateFromError() {
    return { failed: true };
  }

  componentDidCatch(error, info) {
    console.error('A page failed to render', error, info?.componentStack);
  }

  render() {
    return this.state.failed ? <PageFailed /> : this.props.children;
  }
}
