<script lang="ts">
  import { onMount } from 'svelte';
  import RecordingPanel from './components/RecordingPanel.svelte';
  import VideosPanel from './components/VideosPanel.svelte';
  import SettingsPanel from './components/SettingsPanel.svelte';
  import UpdatePanel from './components/UpdatePanel.svelte';
  import ActivityPanel from './components/ActivityPanel.svelte';
  import FileResultsPanel from './components/FileResultsPanel.svelte';
  import WindowPanel from './components/WindowPanel.svelte';
  import { createSession } from './lib/session.svelte';
  import { ipc } from './lib/ipc';
  import { shortcut } from './lib/keyboard';
  import { t } from './lib/i18n';
  import icon from '../assets/icon.svg';
  const app = createSession();
  const data = app.data;
  onMount(() => {
    void app.initialize();
    return app.dispose;
  });
  $effect(() => {
    document.title = data.windowName
      ? `TakeDock — ${data.windowName}`
      : 'TakeDock';
    document.documentElement.lang = data.settings.language;
    document.documentElement.dir =
      data.settings.language === 'ar' ? 'rtl' : 'ltr';
  });
  function keyboard(event: KeyboardEvent) {
    const action = shortcut(event);
    if (!action) return;
    event.preventDefault();
    if (action === 'newWindow') app.newWindow();
    else if (action === 'record')
      app.activate(data.session.predicted === 'idle' ? 'start' : 'stop');
    else if (action === 'pause')
      app.activate(data.session.predicted === 'paused' ? 'resume' : 'pause');
    else {
      data.view = action;
      if (action === 'videos') void app.refresh();
    }
  }
</script>

<svelte:window onkeydown={keyboard} />
<header class="app-header">
  <div>
    <h1>TakeDock{data.windowName ? ` — ${data.windowName}` : ''}</h1>
    <div class="phone-status">
      <p>
        {t(data.settings.language, 'connection')}: {t(
          data.settings.language,
          data.session.connected ? 'connected' : 'disconnected',
        )}
      </p>
      {#if data.session.connected}
        <p>
          {t(data.settings.language, 'phoneBattery')}:
          {#if data.session.battery_percent != null}
            <bdi dir="ltr">{data.session.battery_percent}%</bdi>
          {:else}
            {t(data.settings.language, 'batteryUnavailable')}
          {/if}
        </p>
        <p>
          {t(data.settings.language, 'quietMode')}: {t(
            data.settings.language,
            `quiet_${data.session.quiet}`,
          )}
        </p>
      {/if}
    </div>
  </div>
  <img class="app-icon" src={icon} alt="" width="64" height="64" />
</header>
<nav class="navigation">
  <button
    class={{ active: data.view === 'recording' }}
    onclick={() => (data.view = 'recording')}
  >
    {t(data.settings.language, 'recording')}
  </button><button
    class={{ active: data.view === 'videos' }}
    onclick={() => {
      data.view = 'videos';
      void app.refresh();
    }}
  >
    {t(data.settings.language, 'videos')}
  </button><button
    class={{ active: data.view === 'settings' }}
    onclick={() => (data.view = 'settings')}
  >
    {t(data.settings.language, 'settings')}
  </button>
</nav>
<main>
  {#if data.view === 'recording'}<RecordingPanel
      state={data.session}
      language={data.settings.language}
      onAction={app.activate}
      onDiscard={app.discard}
    />{/if}
  {#if data.view === 'videos'}<VideosPanel
      videos={data.videos}
      pendingKeys={data.pendingKeys}
      generation={data.listingGeneration}
      connected={data.session.connected}
      loading={data.loading}
      language={data.settings.language}
      onRefresh={() => void app.refresh()}
      onJob={app.job}
    />{/if}
  {#if data.view === 'settings'}<SettingsPanel
      settings={data.settings}
      onSave={(settings) => void app.save(settings)}
      onAdb={ipc.adb}
      onReconnect={app.reconnect}
      onError={app.fail}
    >
      <h3>{t(data.settings.language, 'quietMode')}</h3>
      <p class="hint">{t(data.settings.language, 'quietHelp')}</p>
      {#if data.session.connected && data.session.observer_ready}
        {#if data.session.foreground}
          <p>{t(data.settings.language, 'quiet_leave_camera')}</p>
        {:else}
          <button type="button" onclick={app.quietSettings}>
            {t(data.settings.language, 'quietSettings')}
          </button>
        {/if}
      {/if}
      <WindowPanel
        name={data.windowName}
        language={data.settings.language}
        onRename={app.renameWindow}
        onNew={app.newWindow}
      /><UpdatePanel
        language={data.settings.language}
        update={data.update}
        onCheck={app.checkUpdates}
        onInstall={app.installUpdate}
      />
    </SettingsPanel>{/if}
  {#if data.result}<section class="panel result-panel">
      <h2>{t(data.settings.language, 'result')}</h2>
      <p class="result-text">{t(data.settings.language, data.result)}</p>
    </section>{/if}
  <ActivityPanel
    jobs={data.jobs}
    notices={data.fileResults.notices}
    onCancel={app.cancel}
    loading={data.loading}
    language={data.settings.language}
  />
  <FileResultsPanel
    notices={data.fileResults.notices}
    history={data.fileResults.history}
    language={data.settings.language}
    onHide={app.hideFileResult}
  />
</main>
