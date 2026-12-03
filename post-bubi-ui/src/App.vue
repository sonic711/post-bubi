<template>
  <a class="skip-link" :href="formatPage ? '#format-manager' : '#request-editor'" @click.prevent="focusActiveWorkspace">{{ formatPage ? '跳到電文格式' : '跳到請求工作區' }}</a>
  <main class="workspace" :style="workspaceStyle" :class="{ 'mobile-nav-open': mobileNavigationOpen, 'show-format-page': formatPage }">
      <header class="app-header">
        <button class="icon-action-button mobile-nav-toggle" type="button" title="開啟工作區導覽" aria-label="開啟工作區導覽" :aria-expanded="mobileNavigationOpen" aria-controls="workspace-sidebar" @click="mobileNavigationOpen = !mobileNavigationOpen"><PanelLeft :size="20" aria-hidden="true" /></button>
        <div class="brand" aria-label="Post Bubi" translate="no">
          <img :src="postBubiLogo" alt="Post Bubi" width="60" height="52" />
          <div class="brand-copy">
            <strong>Post Bubi</strong>
            <span>API WORKSPACE</span>
          </div>
        </div>
        <nav class="workspace-page-nav" aria-label="工作區頁面">
          <button type="button" title="工作台" aria-label="工作台" :aria-current="!formatPage ? 'page' : undefined" @click="navigateWorkspacePage(false)"><PanelLeft :size="16" /><span>工作台</span></button>
          <button type="button" title="電文格式" aria-label="電文格式" :aria-current="formatPage ? 'page' : undefined" @click="openTextFormats(false)"><TableProperties :size="16" /><span>電文格式</span></button>
        </nav>
        <div class="workspace-location"><span class="header-divider"></span><Archive :size="15" aria-hidden="true" /><span>個人工作區</span></div>
        <div class="app-header-actions">
        <button class="header-environment" type="button" :disabled="!activeEnvironment" @click="openEnvironmentManager" :title="activeEnvironment ? `管理 Environment：${activeEnvironment.name}` : '無 Environment'"><span class="environment-indicator"></span><span class="header-environment-name">{{ activeEnvironment?.name || '無 Environment' }}</span></button>
        <div class="theme-switch" role="group" aria-label="Theme">
          <button
            type="button"
            :class="{ active: themeMode === 'light' }"
            :aria-pressed="themeMode === 'light'"
            title="Light theme"
            aria-label="Light theme"
            @click="setTheme('light')"
          >
            <Sun :size="15" aria-hidden="true" />
          </button>
          <button
            type="button"
            :class="{ active: themeMode === 'dark' }"
            :aria-pressed="themeMode === 'dark'"
            title="Dark theme"
            aria-label="Dark theme"
            @click="setTheme('dark')"
          >
            <Moon :size="15" aria-hidden="true" />
          </button>
        </div>
        </div>
      </header>
    <button v-if="mobileNavigationOpen" class="mobile-sidebar-scrim" type="button" aria-label="關閉工作區導覽" @click="mobileNavigationOpen = false"></button>
    <aside v-show="!formatPage" id="workspace-sidebar" class="sidebar" :class="{ 'is-collapsed': sidebarCollapsed }" aria-label="工作區導覽">
      <div class="sidebar-rail" aria-hidden="true"><Archive :size="22" /></div>
      <div class="sidebar-actions">
        <button class="primary-button full-button" type="button" :disabled="loadingCollections" @click="createCollection">
          <Plus class="button-icon" :size="17" aria-hidden="true" />
          新增 Collection
        </button>
        <div class="archive-actions">
          <button class="secondary-button" type="button" title="匯出工作區 ZIP" aria-label="匯出工作區 ZIP" @click="exportWorkspace">
            <Download class="button-icon" :size="16" aria-hidden="true" />
          </button>
          <label class="secondary-button import-button" title="匯入 ZIP" aria-label="匯入 ZIP">
            <Upload class="button-icon" :size="16" aria-hidden="true" />
            <input type="file" aria-label="匯入工作區 ZIP" accept=".zip,application/zip" @change="importWorkspace" />
          </label>
        </div>
      </div>
      <section class="environment-panel" aria-label="Environment">
        <div class="section-title">
          <span class="section-label"><Layers :size="14" aria-hidden="true" />Environment</span>
          <span class="section-count">{{ activeEnvironmentVariableCount }}</span>
        </div>
        <div class="environment-controls">
          <select v-model="activeEnvironmentId" aria-label="目前 Environment" @change="selectActiveEnvironment">
            <option value="">未選擇 Environment</option>
            <option v-for="environment in environments" :key="environment.id" :value="String(environment.id)">
              {{ environment.name }}
            </option>
          </select>
          <button class="icon-action-button" type="button" title="新增 Environment" aria-label="新增 Environment" @click="startCreateEnvironment"><Plus :size="16" aria-hidden="true" /></button>
          <button class="icon-action-button" type="button" title="管理 Environment 變數" aria-label="管理 Environment 變數" :disabled="!activeEnvironment" @click="openEnvironmentManager"><Settings :size="15" aria-hidden="true" /></button>
          <div class="environment-menu-wrapper">
            <button class="icon-action-button" type="button" title="Environment 操作" aria-label="Environment 操作" @click.stop="toggleEnvironmentMenu"><MoreHorizontal :size="17" aria-hidden="true" /></button>
            <div v-if="environmentMenuOpen" class="tree-action-menu environment-action-menu">
              <button type="button" :disabled="!activeEnvironment" @click="exportEnvironment"><Download :size="15" aria-hidden="true" />匯出 Environment</button>
              <label class="menu-file-action">
                <Upload :size="15" aria-hidden="true" />匯入 Environment
                <input type="file" accept=".zip,application/zip" @change="importEnvironment" />
              </label>
              <button type="button" :disabled="!activeEnvironment" @click="openEnvironmentCopy"><Copy :size="15" aria-hidden="true" />複製 Environment</button>
            </div>
          </div>
        </div>
      </section>
      <section class="sidebar-section tree">
        <div class="section-title">
          <span class="section-label"><Archive :size="14" aria-hidden="true" />Collections</span>
          <span class="section-count">{{ collections.length }}</span>
        </div>
        <div class="collection-search">
          <Search :size="15" aria-hidden="true" />
          <input v-model="collectionSearch" type="search" autocomplete="off" spellcheck="false" aria-label="搜尋 Collections 與 Requests" placeholder="搜尋請求…" />
          <button v-if="collectionSearch" class="search-clear" type="button" title="清除搜尋" aria-label="清除搜尋" @click="collectionSearch = ''"><X :size="14" aria-hidden="true" /></button>
        </div>
        <p v-if="collectionSearch && !visibleCollections.length" class="empty-text" role="status">沒有符合的項目</p>
        <p v-if="!collections.length" class="empty-text">尚無 Collection</p>
        <div v-for="collection in visibleCollections" :key="collection.id" class="collection-block">
          <div
            class="collection-row"
            :class="treeRowClasses('collection', collection.id)"
            @dragover.prevent="markTreeDropTarget('collection', collection.id)"
            @dragleave="clearTreeDropTarget('collection', collection.id)"
            @drop="dropOnCollection(collection)"
          >
            <button
              class="tree-collapse-button"
              type="button"
              :class="{ collapsed: isCollectionCollapsed(collection.id) }"
              :title="isCollectionCollapsed(collection.id) ? `展開 ${collection.name}` : `收合 ${collection.name}`"
              :aria-label="isCollectionCollapsed(collection.id) ? `展開 ${collection.name}` : `收合 ${collection.name}`"
              :aria-expanded="!isCollectionCollapsed(collection.id)"
              @click.stop="toggleCollectionCollapsed(collection.id)"
            >
              <ChevronDown :size="16" aria-hidden="true" />
            </button>
            <button
              class="tree-item collection-item"
              type="button"
              draggable="true"
              :class="{ active: selectedCollectionId === collection.id && !selectedFolderId && !selectedRequestId }"
              :title="collection.name"
              @dragstart="startTreeDrag('collection', collection, collection, $event)"
              @dragend="endTreeDrag"
              @click="selectCollection(collection.id)"
            >
              <GripVertical class="tree-drag-handle" :size="15" aria-hidden="true" />
              <Archive class="tree-item-icon collection-icon" :size="16" aria-hidden="true" />
              <span>{{ collection.name }}</span>
            </button>
            <button
              class="tree-menu-button"
              type="button"
              :title="`${collection.name} 操作`"
              :aria-label="`${collection.name} 操作`"
              :aria-expanded="openTreeMenu === treeMenuId('collection', collection.id)"
              @click.stop="toggleTreeMenu(treeMenuId('collection', collection.id))"
            >
              <MoreHorizontal :size="18" aria-hidden="true" />
            </button>
            <div v-if="openTreeMenu === treeMenuId('collection', collection.id)" class="tree-action-menu">
              <button type="button" @click="prepareNewRequest(collection.id, null)"><Plus :size="15" aria-hidden="true" />新增 Request</button>
              <button type="button" @click="createFolderFromMenu(collection.id, null)"><FolderPlus :size="15" aria-hidden="true" />新增 Folder</button>
              <label class="menu-file-action" @click.stop>
                <Upload :size="15" aria-hidden="true" />匯入 Request
                <input type="file" accept=".zip,application/zip" @change="importRequestToTarget($event, collection.id, null)" />
              </label>
              <button type="button" @click="exportCollection(collection)"><Download :size="15" aria-hidden="true" />匯出 Collection</button>
              <button type="button" @click="openCollectionRename(collection)"><Pencil :size="15" aria-hidden="true" />重新命名</button>
              <button type="button" class="danger-menu-item" :disabled="deletingCollection" @click="deleteCollectionFromMenu(collection)"><Trash2 :size="15" aria-hidden="true" />刪除 Collection</button>
            </div>
          </div>
          <div v-if="!isCollectionCollapsed(collection.id)" class="collection-children">
          <div v-for="folder in folderRows(collection)" :key="folder.id" class="folder-group">
            <div
              class="folder-row"
              :class="treeRowClasses('folder', folder.id)"
              :style="{ paddingLeft: `${folder.depth * 14}px` }"
              @dragover.prevent.stop="markTreeDropTarget('folder', folder.id)"
              @dragleave.stop="clearTreeDropTarget('folder', folder.id)"
              @drop.stop="dropOnFolder(folder, collection)"
            >
              <button
                class="tree-item folder-item"
                type="button"
                draggable="true"
                :class="{ active: selectedFolderId === folder.id && !selectedRequestId }"
                :title="folder.name"
                @dragstart="startTreeDrag('folder', folder, collection, $event)"
                @dragend="endTreeDrag"
                @click="selectFolder(folder)"
              >
                <GripVertical class="tree-drag-handle" :size="15" aria-hidden="true" />
                <Folder class="tree-item-icon folder-icon" :size="16" aria-hidden="true" />
                <span>{{ folder.name }}</span>
              </button>
              <button
                class="tree-menu-button"
                type="button"
                :title="`${folder.name} 操作`"
                :aria-label="`${folder.name} 操作`"
                :aria-expanded="openTreeMenu === treeMenuId('folder', folder.id)"
                @click.stop="toggleTreeMenu(treeMenuId('folder', folder.id))"
              >
                <MoreHorizontal :size="18" aria-hidden="true" />
              </button>
              <div v-if="openTreeMenu === treeMenuId('folder', folder.id)" class="tree-action-menu">
                <button type="button" @click="prepareNewRequest(collection.id, folder.id)"><Plus :size="15" aria-hidden="true" />新增 Request</button>
                <button type="button" @click="createFolderFromMenu(collection.id, folder.id)"><FolderPlus :size="15" aria-hidden="true" />新增子 Folder</button>
                <label class="menu-file-action" @click.stop>
                  <Upload :size="15" aria-hidden="true" />匯入 Request
                  <input type="file" accept=".zip,application/zip" @change="importRequestToTarget($event, collection.id, folder.id)" />
                </label>
                <button type="button" class="danger-menu-item" :disabled="deletingFolder" @click="deleteFolderFromMenu(collection, folder)"><Trash2 :size="15" aria-hidden="true" />刪除 Folder</button>
              </div>
            </div>
            <div
              v-for="request in requestsInFolder(collection, folder.id)"
              :key="request.id"
              :style="{ paddingLeft: `${folder.depth * 14 + 38}px` }"
              class="request-row"
              :class="treeRowClasses('request', request.id)"
              @dragover.prevent.stop="markTreeDropTarget('request', request.id)"
              @dragleave.stop="clearTreeDropTarget('request', request.id)"
              @drop.stop="dropOnRequest(request, collection)"
            >
              <button
                class="tree-item request-item"
                type="button"
                draggable="true"
                :class="{ active: selectedRequestId === request.id }"
                :title="`${request.type} · ${request.name}`"
                @dragstart="startTreeDrag('request', request, collection, $event)"
                @dragend="endTreeDrag"
                @click="selectRequest(request)"
              >
                <GripVertical class="tree-drag-handle" :size="15" aria-hidden="true" />
                <component
                  :is="requestTreeIcon(request.type)"
                  class="tree-item-icon request-icon"
                  :class="`request-icon-${request.type.toLowerCase().replace('_', '-')}`"
                  :size="16"
                  aria-hidden="true"
                />
                <span>{{ request.name }}</span>
              </button>
              <button class="tree-menu-button" type="button" title="Request 操作" aria-label="Request 操作" :aria-expanded="openTreeMenu === treeMenuId('request', request.id)" @click.stop="toggleTreeMenu(treeMenuId('request', request.id))">
                <MoreHorizontal :size="18" aria-hidden="true" />
              </button>
              <div v-if="openTreeMenu === treeMenuId('request', request.id)" class="tree-action-menu request-action-menu">
                <button type="button" @click="exportRequest(request)"><Download :size="15" aria-hidden="true" />匯出 Request</button>
                <button type="button" @click="duplicateRequestFromMenu(request)"><Copy :size="15" aria-hidden="true" />複製 Request</button>
                <button type="button" class="danger-menu-item" :disabled="deleting" @click="deleteRequestFromMenu(request)"><Trash2 :size="15" aria-hidden="true" />刪除 Request</button>
              </div>
            </div>
          </div>
          <div
            v-for="request in requestsInFolder(collection, null)"
            :key="request.id"
            class="request-row"
            :class="treeRowClasses('request', request.id)"
            @dragover.prevent.stop="markTreeDropTarget('request', request.id)"
            @dragleave.stop="clearTreeDropTarget('request', request.id)"
            @drop.stop="dropOnRequest(request, collection)"
          >
            <button
              class="tree-item request-item"
              type="button"
              draggable="true"
              :class="{ active: selectedRequestId === request.id }"
              :title="`${request.type} · ${request.name}`"
              @dragstart="startTreeDrag('request', request, collection, $event)"
              @dragend="endTreeDrag"
              @click="selectRequest(request)"
            >
              <GripVertical class="tree-drag-handle" :size="15" aria-hidden="true" />
              <component
                :is="requestTreeIcon(request.type)"
                class="tree-item-icon request-icon"
                :class="`request-icon-${request.type.toLowerCase().replace('_', '-')}`"
                :size="16"
                aria-hidden="true"
              />
              <span>{{ request.name }}</span>
            </button>
            <button class="tree-menu-button" type="button" title="Request 操作" aria-label="Request 操作" :aria-expanded="openTreeMenu === treeMenuId('request', request.id)" @click.stop="toggleTreeMenu(treeMenuId('request', request.id))">
              <MoreHorizontal :size="18" aria-hidden="true" />
            </button>
            <div v-if="openTreeMenu === treeMenuId('request', request.id)" class="tree-action-menu request-action-menu">
              <button type="button" @click="exportRequest(request)"><Download :size="15" aria-hidden="true" />匯出 Request</button>
              <button type="button" @click="duplicateRequestFromMenu(request)"><Copy :size="15" aria-hidden="true" />複製 Request</button>
              <button type="button" class="danger-menu-item" :disabled="deleting" @click="deleteRequestFromMenu(request)"><Trash2 :size="15" aria-hidden="true" />刪除 Request</button>
            </div>
          </div>
          </div>
        </div>
      </section>
      <section class="sidebar-section proto-panel" :class="{ collapsed: !protoPanelExpanded && protos.length }">
        <div class="section-title">
          <button class="section-collapse-button" type="button" :aria-expanded="protoPanelExpanded" @click="toggleProtoPanel">
            <ChevronDown class="collapse-indicator" :size="15" aria-hidden="true" />
            <span>Protos</span>
            <span class="section-count">{{ protos.length }}</span>
          </button>
        </div>
        <div v-if="protoPanelExpanded || !protos.length" class="proto-panel-content">
          <label class="secondary-button proto-upload-button">
            <Upload class="button-icon" :size="16" aria-hidden="true" />
            上傳 Proto
            <input type="file" accept=".proto" @change="uploadProto" />
          </label>
          <p v-if="!protos.length" class="empty-text">尚無 Proto</p>
          <button
            v-for="proto in protos"
            :key="proto.protoId"
            class="tree-item proto-item"
            type="button"
            :class="{ active: selectedProto?.protoId === proto.protoId }"
            :title="proto.filename"
            @click="inspectProto(proto)"
          >
            <FileCode2 class="tree-item-icon proto-icon" :size="16" aria-hidden="true" />
            {{ proto.filename }}
          </button>
          <div v-if="selectedProtoInspect" class="proto-inspect">
            <div class="proto-package">{{ selectedProtoInspect.packageName || '無 package' }}</div>
            <div v-for="service in selectedProtoInspect.services" :key="service.name" class="proto-service">
              <strong>{{ service.name }}</strong>
              <button
                v-for="method in service.methods"
                :key="method.name"
                class="proto-method-button"
                type="button"
                @click="applyProtoMethod(service, method)"
              >
                {{ method.name }}({{ method.requestType }}) returns ({{ method.responseType }})
              </button>
            </div>
            <div v-if="selectedProtoInspect.messages.length" class="proto-messages">
              Messages: {{ selectedProtoInspect.messages.join(', ') }}
            </div>
          </div>
        </div>
        <p v-else class="proto-collapsed-summary" :title="selectedProto?.filename || ''">
          {{ selectedProto?.filename || `${protos.length} 個 Proto 已收合` }}
        </p>
      </section>
    </aside>
    <div
      v-show="!formatPage"
      class="sidebar-resize-handle"
      :class="{ active: resizingSidebar }"
      role="separator"
      :aria-label="sidebarCollapsed ? '向右拖曳展開側欄' : '調整側欄寬度；向左拖曳可收合'"
      aria-orientation="vertical"
      tabindex="0"
      @pointerdown.prevent="startSidebarResize"
      @keydown="handleSidebarResizeKeydown"
    ></div>

    <TextFormatManager v-if="formatPage" ref="textFormatManager" :seed="textFormatSeed" @changed="loadFixedWidthResources" />
    <section v-show="!formatPage" id="request-editor" ref="panelElement" class="panel" :style="panelStyle" tabindex="-1" aria-label="請求工作區">
      <section class="request-meta">
        <div class="request-title">
          <h1 class="sr-only">{{ requestName || 'Request 工作區' }}</h1>
          <span class="context-text"><Archive :size="13" aria-hidden="true" />{{ selectedContextLabel }}</span>
          <div class="request-name-line">
            <component :is="requestTreeIcon(requestType)" :size="19" :class="`request-icon-${requestType.toLowerCase().replace('_', '-')}`" aria-hidden="true" />
            <input v-model="requestName" aria-label="Request name" autocomplete="off" spellcheck="false" />
            <span v-if="hasUnsavedChanges" class="unsaved-dot" title="未儲存變更" aria-label="未儲存變更"></span>
          </div>
        </div>
        <span class="status-pill" :class="{ dirty: hasUnsavedChanges }" :title="workspaceStatus" aria-live="polite">
          {{ hasUnsavedChanges ? '未儲存變更' : (workspaceStatus || '已儲存') }}
        </span>
      </section>
      <header class="toolbar" :class="`toolbar-${requestType.toLowerCase()}`">
        <select v-model="requestType" class="type-select" aria-label="Request type" @change="handleRequestTypeChange">
          <option value="HTTP">HTTP</option>
          <option value="GRPC">gRPC</option>
          <option value="GRPC_BUR">gRPC BUR</option>
        </select>
        <template v-if="requestType === 'HTTP'">
          <select v-model="method" class="method-select" :class="`method-${method.toLowerCase()}`" aria-label="HTTP method">
            <option>GET</option>
            <option>POST</option>
            <option>PUT</option>
            <option>PATCH</option>
            <option>DELETE</option>
          </select>
          <input v-model="url" class="target-input" aria-label="URL" />
          <button
            class="icon-action-button toolbar-curl-button"
            type="button"
            title="產生 cURL"
            aria-label="產生 cURL"
            :disabled="sending"
            @click="openCurlDialog"
          ><Terminal :size="18" aria-hidden="true" /></button>
          <button
            class="icon-action-button toolbar-batch-button"
            type="button"
            title="HTTP 批次執行"
            aria-label="HTTP 批次執行"
            :disabled="sending"
            @click="openBatchRunner"
          ><Timer :size="18" aria-hidden="true" /></button>
        </template>
        <template v-else-if="requestType === 'GRPC'">
          <input v-model="grpcTarget" class="target-input" aria-label="gRPC target" placeholder="localhost:50051" />
          <input v-model="grpcFullMethod" class="target-input" aria-label="gRPC method" placeholder="package.Service/Method" />
          <button
            class="icon-action-button toolbar-batch-button"
            type="button"
            title="gRPC 批次執行"
            aria-label="gRPC 批次執行"
            :disabled="sending"
            @click="openBatchRunner"
          ><Timer :size="18" aria-hidden="true" /></button>
        </template>
        <template v-else>
          <input v-model="grpcBurTarget" class="target-input" aria-label="gRPC BUR target" placeholder="10.1.11.34:50003" />
          <input class="target-input fixed-method-input" aria-label="gRPC BUR method" value="Service/rpcPeriphery" disabled />
          <button
            class="icon-action-button toolbar-batch-button"
            type="button"
            title="gRPC BUR 批次執行"
            aria-label="gRPC BUR 批次執行"
            :disabled="sending"
            @click="openBatchRunner"
          ><Timer :size="18" aria-hidden="true" /></button>
        </template>
        <button class="icon-action-button toolbar-save-button" type="button" :title="selectedRequestId ? '儲存 Request' : '另存 Request'" :aria-label="selectedRequestId ? '儲存 Request' : '另存 Request'" :disabled="!selectedCollectionId || saving || preparingRequest || batchStarting" @click="saveRequest">
          <Save class="button-icon" :size="16" aria-hidden="true" />
        </button>
        <button class="send-button" type="button" :disabled="sending || saving || preparingRequest || batchStarting" @click="sendCurrentRequest">
          <LoaderCircle v-if="saving || sending || preparingRequest" class="button-icon spin" :size="16" aria-hidden="true" />
          <Send v-else class="button-icon send-icon" :size="16" aria-hidden="true" />
          {{ saving ? '儲存中' : preparingRequest ? '準備中' : sending ? '送出中' : '送出' }}
        </button>
        <button v-if="sending" class="cancel-button" type="button" :disabled="cancelling" @click="cancelCurrentRequest">
          <X class="button-icon" :size="17" aria-hidden="true" />
          {{ cancelling ? '取消中' : '取消' }}
        </button>
      </header>

      <section class="editor">
        <nav class="tabs" role="tablist" aria-label="Request 分頁" @keydown="handleTabKeydown">
          <button
            v-for="tab in requestTabs"
            :key="tab.key"
            class="tab"
            :class="{ active: activeRequestTab === tab.key }"
            type="button"
            role="tab"
            :id="`request-tab-${tab.key}`"
            :aria-selected="activeRequestTab === tab.key"
            :tabindex="activeRequestTab === tab.key ? 0 : -1"
            aria-controls="request-editor-content"
            @click="activeRequestTab = tab.key"
          >
            <component :is="tab.icon" :size="14" aria-hidden="true" />{{ tab.label }}
            <span v-if="tab.key === 'headers' && requestType === 'HTTP' && enabledHeaderCount" class="tab-count">{{ enabledHeaderCount }}</span>
            <span v-if="tab.key === 'cookies' && enabledCookies.length" class="tab-count">{{ enabledCookies.length }}</span>
          </button>
        </nav>
        <div id="request-editor-content" class="editor-content" role="tabpanel" :aria-labelledby="`request-tab-${activeRequestTab}`">
        <div v-if="activeRequestTab === 'params' && requestType === 'HTTP'" class="editor-pane">
          <label>Query Params</label>
          <textarea v-model="paramsText" spellcheck="false" aria-label="Query Params"></textarea>
        </div>

        <div v-if="activeRequestTab === 'params' && requestType === 'GRPC'" class="grpc-pane">
          <label>
            Host
            <input v-model="grpcHost" placeholder="localhost" />
          </label>
          <label>
            Port
            <input v-model="grpcPort" placeholder="50051 或 {{grpcPort}}" />
          </label>
          <label>
            Service
            <input v-model="grpcServiceName" placeholder="package.Service" />
          </label>
          <label>
            Method
            <input v-model="grpcMethodName" placeholder="UnaryMethod" />
          </label>
        </div>

        <div v-if="activeRequestTab === 'params' && requestType === 'GRPC_BUR'" class="grpc-pane">
          <label>
            Host
            <input v-model="grpcBurHost" placeholder="10.1.11.34" />
          </label>
          <label>
            Port
            <input v-model="grpcBurPort" placeholder="50003 或 {{grpcBurPort}}" />
          </label>
          <label>
            Service
            <input value="com.bot.fsap.model.grpc.common.Service" disabled />
          </label>
          <label>
            Method
            <input value="rpcPeriphery" disabled />
          </label>
        </div>

        <div v-if="activeRequestTab === 'headers'" class="editor-pane headers-pane">
          <template v-if="requestType === 'HTTP'">
            <div class="headers-pane-heading">
              <span>Headers</span>
              <button
                class="icon-action-button headers-collapse-button"
                type="button"
                :title="headersExpanded ? '收合 Headers' : '展開 Headers'"
                :aria-label="headersExpanded ? '收合 Headers' : '展開 Headers'"
                :aria-expanded="headersExpanded"
                @click="toggleHeadersPanel"
              ><ChevronDown :size="17" :class="{ collapsed: !headersExpanded }" aria-hidden="true" /></button>
              <button class="icon-action-button raw-headers-trigger" type="button" title="匯入 Raw Headers" aria-label="匯入 Raw Headers"
                :disabled="sending || saving || preparingRequest || batchStarting" @click="openRawHeadersImport">
                <ClipboardPaste :size="17" aria-hidden="true" />
              </button>
            </div>
            <div v-if="headersExpanded" class="key-value-editor">
              <div class="key-value-scroll">
                <p v-if="cookieHeaderOverridden" class="cookie-precedence">Cookie header 以 Cookies 分頁為準。</p>
                <div class="key-value-header">
                  <span></span>
                  <span></span>
                  <span>Key</span>
                  <span>Value</span>
                  <span></span>
                </div>
                <div
                  v-for="header in headerRows"
                  :key="header.id"
                  class="key-value-row"
                  :class="{
                    'is-dragging': draggingHeaderRowId === header.id,
                    'is-drop-target': headerDropTargetId === header.id,
                  }"
                  @dragover.prevent="markHeaderDropTarget(header.id)"
                  @dragleave="clearHeaderDropTarget(header.id)"
                  @drop="dropHeaderRow(header.id)"
                >
                  <input v-model="header.enabled" type="checkbox" aria-label="啟用 Header" />
                  <span
                    class="header-drag-handle"
                    draggable="true"
                    title="拖曳排序 Header"
                    aria-label="拖曳排序 Header"
                    @dragstart.stop="startHeaderDrag(header.id, $event)"
                    @dragend="endHeaderDrag"
                  ><GripVertical :size="17" aria-hidden="true" /></span>
                  <input v-model="header.name" aria-label="Header key" placeholder="Header name" />
                  <input v-model="header.value" aria-label="Header value" placeholder="Value" />
                  <button class="icon-danger-button" type="button" title="刪除 Header" aria-label="刪除 Header" @click="removeHeaderRow(header.id)"><Trash2 :size="16" aria-hidden="true" /></button>
                </div>
              </div>
              <button class="secondary-button add-row-button" type="button" @click="addHeaderRow"><Plus :size="16" aria-hidden="true" />新增 Header</button>
            </div>
            <p v-else class="headers-collapsed-summary">已收合 {{ headerRows.length }} 筆 Header</p>
          </template>
          <template v-else>
            <label>Metadata</label>
            <textarea v-if="requestType === 'GRPC'" v-model="grpcMetadataText" spellcheck="false" aria-label="Metadata"></textarea>
            <textarea v-else v-model="grpcBurMetadataText" spellcheck="false" aria-label="gRPC BUR Metadata"></textarea>
          </template>
        </div>

        <div v-if="activeRequestTab === 'cookies' && requestType === 'HTTP'" class="editor-pane cookies-pane">
          <div class="headers-pane-heading">
            <span>Cookies</span>
            <button class="icon-action-button cookie-visibility" type="button" title="顯示 Cookie 值"
              aria-label="顯示 Cookie 值" :aria-pressed="cookieValuesVisible" :disabled="!cookieRows.length"
              @click="cookieValuesVisible = !cookieValuesVisible">
              <component :is="cookieValuesVisible ? EyeOff : Eye" :size="17" aria-hidden="true" />
            </button>
            <button class="icon-action-button" type="button" title="新增 Cookie" aria-label="新增 Cookie" @click="addCookieRow">
              <Plus :size="17" aria-hidden="true" />
            </button>
          </div>
          <div class="cookie-scroll">
            <p v-if="cookieHeaderOverridden" class="cookie-precedence">這些 Cookies 會取代本次送出的 Cookie header。</p>
            <p v-if="!cookieRows.length" class="cookie-empty">尚未設定 Cookie</p>
            <div v-else class="cookie-columns" aria-hidden="true"><span></span><span>名稱</span><span>值</span><span></span></div>
            <div v-for="(row, index) in cookieRows" :key="row.id" class="cookie-row" :class="{ 'cookie-disabled': !row.enabled }">
              <input v-model="row.enabled" type="checkbox" :aria-label="`啟用 Cookie ${index + 1}`" />
              <input :id="`cookie-name-${row.id}`" v-model="row.name" :aria-label="`Cookie 名稱 ${index + 1}`" placeholder="session"
                spellcheck="false" autocapitalize="off" autocomplete="off" :aria-invalid="Boolean(cookieRowErrors[index])"
                :aria-describedby="cookieRowErrors[index] ? `cookie-error-${row.id}` : undefined" />
              <input v-model="row.value" :type="cookieValuesVisible ? 'text' : 'password'" :aria-label="`Cookie 值 ${index + 1}`"
                placeholder="{{sessionId}}" spellcheck="false" autocapitalize="off" autocomplete="off"
                :aria-invalid="Boolean(cookieRowErrors[index])" :aria-describedby="cookieRowErrors[index] ? `cookie-error-${row.id}` : undefined" />
              <button class="icon-danger-button" type="button" title="刪除 Cookie" :aria-label="`刪除 Cookie ${index + 1}`"
                @click="removeCookieRow(row.id)"><Trash2 :size="16" aria-hidden="true" /></button>
              <p v-if="cookieRowErrors[index]" :id="`cookie-error-${row.id}`" class="cookie-row-error">{{ cookieRowErrors[index] }}</p>
            </div>
          </div>
        </div>

        <div v-if="activeRequestTab === 'body'" class="editor-pane body-pane">
          <div v-if="requestType === 'HTTP'" class="body-toolbar">
            <label for="body-type">Body Type</label>
            <select id="body-type" v-model="bodyType">
              <option value="none">none</option>
              <option value="json">JSON</option>
              <option value="raw">raw text</option>
              <option value="x-www-form-urlencoded">x-www-form-urlencoded</option>
              <option value="form-data">form-data</option>
            </select>
            <button
              v-if="bodyType === 'json'"
              class="secondary-button compact-button"
              type="button"
              @click="formatActiveJson"
            >
              <span aria-hidden="true">{ }</span>
              自動排版
            </button>
          </div>
          <div v-if="requestType === 'HTTP' && bodyType === 'form-data'" class="form-data-editor">
            <div class="form-data-header">
              <span>Type</span>
              <span>Name</span>
              <span>Value / File</span>
              <span></span>
            </div>
            <div v-for="part in formDataParts" :key="part.id" class="form-data-row">
              <select v-model="part.type" aria-label="form-data type" @change="resetFormDataFile(part)">
                <option value="text">text</option>
                <option value="file">file</option>
              </select>
              <input v-model="part.name" aria-label="form-data name" placeholder="name" />
              <input
                v-if="part.type === 'text'"
                v-model="part.value"
                aria-label="form-data value"
                placeholder="value"
              />
              <label v-else class="file-picker">
                <input type="file" @change="uploadFormDataFile(part, $event)" />
                <span>{{ part.fileName || '選擇檔案' }}</span>
              </label>
              <button class="icon-danger-button" type="button" title="刪除欄位" aria-label="刪除欄位" @click="removeFormDataPart(part.id)"><Trash2 :size="16" aria-hidden="true" /></button>
            </div>
            <button class="secondary-button add-row-button" type="button" @click="addFormDataPart"><Plus :size="16" aria-hidden="true" />新增欄位</button>
          </div>
          <div v-if="requestType === 'GRPC'" class="json-editor-header">
            <label class="grpc-body-label">{{ showFixedWidthEditor ? 'UTF-8 定長欄位' : 'JSON Request' }}</label>
            <div v-if="grpcFixedWidth.enabled" class="fixed-width-mode" role="group" aria-label="gRPC Body 檢視">
              <button type="button" :aria-pressed="grpcBodyView === 'fields'" @click="grpcBodyView = 'fields'"><TableProperties :size="14" />欄位</button>
              <button type="button" :aria-pressed="grpcBodyView === 'json'" @click="grpcBodyView = 'json'"><Braces :size="14" />JSON</button>
            </div>
            <span v-if="grpcFixedWidth.enabled && !showFixedWidthEditor" class="fixed-width-body-status">data 由定長欄位產生</span>
            <button v-if="!showFixedWidthEditor" class="secondary-button compact-button" type="button" @click="formatActiveJson">
              <span aria-hidden="true">{ }</span>
              自動排版
            </button>
          </div>
          <GrpcFixedWidthEditor v-if="showFixedWidthEditor" v-model="grpcFixedWidth"
            :formats="textFormatOptions"
            :busy="sending || saving || preparingRequest || batchStarting" :loading="grpcFixedWidthLoading"
            :preview="grpcFixedWidthPreview" :error="grpcFixedWidthError"
            @select-format="selectFixedTextFormat" @manage="openTextFormats(false)" @save-format="openTextFormats(true)" @migrate="migrateFixedLabel" @preview="runFixedWidthAction('preview')"
            @import-body="runFixedWidthAction('import-body', $event)" @close-preview="grpcFixedWidthPreview = null" />
          <div v-if="requestType === 'GRPC_BUR'" class="bur-composer">
            <div class="bur-body-header">
              <label>GRPC input 參數</label>
              <button class="secondary-button compact-button" type="button" :disabled="sending" @click="previewGrpcBurRequest">
                <Eye :size="15" aria-hidden="true" />
                產生預覽
              </button>
            </div>
            <label>
              Basic Label
              <div class="basic-label-editor">
                <pre class="basic-label-highlight" aria-hidden="true" v-html="highlightedGrpcBurBasicLabel"></pre>
                <textarea
                  v-model="grpcBurBasicLabel"
                  class="basic-label-input"
                  spellcheck="false"
                  aria-label="Basic Label"
                  @scroll="syncJsonScroll"
                ></textarea>
              </div>
              <span class="field-hint basic-label-hint">
                <span>{{ grpcBurBasicLabel.length }} / {{ grpcBurBasicLabelLength }} chars</span>
                <span v-for="rule in activeFieldRules" :key="rule.id" class="basic-label-chip" :style="{ '--field-rule-color': rule.color }">{{ fieldRuleSummary(rule) }}</span>
              </span>
            </label>
            <label>
              Text Area
              <textarea v-model="grpcBurTextArea" spellcheck="false" aria-label="Text Area"></textarea>
              <span class="field-hint">{{ grpcBurTextAreaLength || '不限' }} chars limit</span>
            </label>
            <details class="bur-preview" :open="Boolean(grpcBurPreview)">
              <summary>Payload Preview</summary>
              <pre>{{ grpcBurPreviewText }}</pre>
            </details>
          </div>
          <div v-if="isJsonBodyEditor && !showFixedWidthEditor" class="json-editor">
            <pre class="json-highlight" aria-hidden="true" v-html="highlightedBodyText"></pre>
            <textarea
              v-model="activeBodyText"
              class="json-input"
              spellcheck="false"
              aria-label="JSON Body"
              @blur="formatActiveJson({ silent: true })"
              @scroll="syncJsonScroll"
            ></textarea>
          </div>
          <div v-if="requestType === 'HTTP' && bodyType === 'none'" class="body-empty-state"><FileText :size="28" aria-hidden="true" /><strong>沒有 Request Body</strong><button class="secondary-button compact-button" type="button" @click="bodyType = 'json'"><Plus :size="14" aria-hidden="true" />使用 JSON</button></div>
          <textarea
            v-else-if="!isJsonBodyEditor && requestType !== 'GRPC_BUR' && bodyType !== 'form-data'"
            v-model="activeBodyText"
            spellcheck="false"
            aria-label="Body"
            :disabled="requestType === 'HTTP' && bodyType === 'none'"
          ></textarea>
        </div>

        <div v-if="activeRequestTab === 'settings'" class="settings-pane">
          <h2 class="pane-title">連線與傳送設定</h2>
          <label>
            Timeout (ms)
            <input v-model.number="timeoutMillis" type="number" min="1" max="300000" />
            <span class="field-hint">預設 30,000 ms（30 秒），最長 300,000 ms</span>
          </label>
          <label v-if="requestType === 'HTTP'" class="check-line">
            <input v-model="followRedirects" type="checkbox" />
            Follow redirects
          </label>
          <label v-if="requestType === 'HTTP'" class="check-line">
            <input v-model="ignoreSslVerification" type="checkbox" />
            略過 HTTPS 憑證驗證
          </label>
          <label v-if="requestType === 'GRPC'" class="check-line">
            <input v-model="grpcPlaintext" type="checkbox" />
            Plaintext
          </label>
          <label v-if="requestType === 'GRPC' && !grpcPlaintext" class="check-line">
            <input v-model="grpcIgnoreTlsVerification" type="checkbox" />
            Ignore TLS certificate verification
          </label>
          <label v-if="requestType === 'GRPC'" class="check-line">
            <input v-model="grpcEncodePayloadDataBase64" type="checkbox" :disabled="grpcFixedWidth.enabled" />
            將 payload.data 編碼為 Base64 後送出
          </label>
          <label v-if="requestType === 'GRPC'" class="check-line">
            <input v-model="grpcFixedWidth.enabled" type="checkbox" @change="toggleGrpcFixedWidth" />
            UTF-8 定長欄位組包
          </label>
          <label v-if="requestType === 'GRPC'">Proto
            <select v-model="grpcProtoId" aria-label="gRPC Proto"><option value="">使用 Server Reflection</option><option v-for="proto in protos" :key="proto.protoId" :value="proto.protoId">{{ proto.filename }}</option></select>
          </label>
          <label v-if="requestType === 'GRPC_BUR'" class="check-line">
            <input v-model="grpcBurPlaintext" type="checkbox" />
            Plaintext
          </label>
          <label v-if="requestType === 'GRPC_BUR' && !grpcBurPlaintext" class="check-line">
            <input v-model="grpcBurIgnoreTlsVerification" type="checkbox" />
            Ignore TLS certificate verification
          </label>
          <section class="field-rule-settings">
            <div class="field-rule-settings-head">
              <div>
                <strong>欄位規則</strong>
                <span class="section-count">{{ fieldRules.length }}</span>
              </div>
              <button class="icon-action-button" type="button" title="新增欄位規則" aria-label="新增欄位規則" @click="addFieldRule"><Plus :size="16" aria-hidden="true" /></button>
            </div>
            <p v-if="!fieldRules.length" class="field-hint">尚未設定欄位規則</p>
            <article v-for="rule in fieldRules" :key="rule.id" class="field-rule-row" :class="{ 'http-field-rule-row': requestType === 'HTTP' }">
              <div class="field-rule-identity">
              <label class="field-rule-enabled"><input v-model="rule.enabled" type="checkbox" :aria-label="`${rule.name || '欄位規則'} 啟用`" /></label>
              <input v-model="rule.name" aria-label="規則名稱" placeholder="規則名稱" maxlength="100" />
              <input v-model="rule.color" class="field-rule-color" type="color" aria-label="規則顏色" />
              <button class="icon-danger-button" type="button" title="刪除欄位規則" aria-label="刪除欄位規則" @click="removeFieldRule(rule.id)"><Trash2 :size="16" aria-hidden="true" /></button>
              </div>
              <div class="field-rule-target">
              <label>動作
              <select v-model="rule.action" aria-label="規則動作">
                <option value="NONE">僅標示</option>
                <option value="INCREMENT">遞增</option>
                <option value="TODAY_DD">今日 DD</option>
              </select>
              </label>
              <template v-if="requestType === 'HTTP'">
                <label class="field-rule-path">JSON Pointer
                <input v-model="rule.path" aria-label="HTTP JSON Pointer" list="http-json-field-options" placeholder="/payload/transaction/id" />
                </label>
              </template>
              <template v-else>
                <label>{{ requestType === 'GRPC' ? '起始 byte' : '起始位置' }}
                <input v-model.number="rule.start" type="number" min="1" aria-label="起始位置" placeholder="起" />
                </label>
                <label>{{ requestType === 'GRPC' ? '結束 byte' : '結束位置' }}
                <input v-model.number="rule.end" type="number" min="1" aria-label="結束位置" placeholder="訖" />
                </label>
              </template>
              </div>
            </article>
            <p v-if="fieldRuleValidationMessage()" class="field-rule-error" role="alert">{{ fieldRuleValidationMessage() }}</p>
            <datalist id="http-json-field-options">
              <option v-for="option in httpJsonFieldOptions" :key="option.path" :value="option.path">{{ option.label }}</option>
            </datalist>
          </section>
          <label v-if="requestType === 'GRPC_BUR'">
            Proto ID
            <input v-model="grpcBurProtoId" placeholder="可留空；若 server 無 reflection 則需填入 protoId" />
          </label>
          <label v-if="requestType === 'GRPC_BUR'">
            電文結構
            <select v-model="grpcBurMessageLayout" aria-label="BUR 電文結構">
              <option value="MCS">TCPIP + MCS + Label + Text</option>
              <option value="TOTA_BOX">TCPIP + TOTA BOX + Label + Text</option>
            </select>
          </label>
          <label v-if="requestType === 'GRPC_BUR' && grpcBurMessageLayout === 'TOTA_BOX'">
            TOTA BOX Hex（6 bytes）
            <input v-model="grpcBurTotaBoxHex" aria-label="TOTA BOX Hex" spellcheck="false" />
          </label>
          <label v-if="requestType === 'GRPC_BUR'">
            TCPIP Header Hex
            <input v-model="grpcBurTcpipHeaderHex" aria-label="TCPIP Header Hex" spellcheck="false" />
          </label>
          <label v-if="requestType === 'GRPC_BUR'" class="check-line">
            <input v-model="grpcBurAutoUpdateTcpipLength" type="checkbox" />
            依電文總 bytes 自動更新 TCPIP 長度
          </label>
          <label v-if="requestType === 'GRPC_BUR'">
            Basic Label Length
            <input v-model.number="grpcBurBasicLabelLength" type="number" min="1" />
          </label>
          <label v-if="requestType === 'GRPC_BUR'">
            Text Area Length
            <input v-model.number="grpcBurTextAreaLength" type="number" min="0" />
          </label>
        </div>
        </div>
      </section>

      <div
        class="response-resize-handle"
        :class="{ active: resizingResponse }"
        role="separator"
        aria-label="調整 Response 高度"
        aria-orientation="horizontal"
        tabindex="0"
        @pointerdown.prevent="startResponseResize"
        @keydown.up.prevent="adjustResponseHeight(24)"
        @keydown.down.prevent="adjustResponseHeight(-24)"
      ></div>
      <section class="response">
        <div class="response-bar">
          <div class="response-heading">
            <ArrowDownToLine :size="16" aria-hidden="true" /><strong>Response</strong>
          </div>
          <div class="response-tools"><span class="response-summary" :class="responseSummaryClass" aria-live="polite">{{ responseSummary }}</span>
          <button class="icon-action-button" type="button" title="Response Body 自動換行" aria-label="Response Body 自動換行" :aria-pressed="wrapResponseLines" :class="{ active: wrapResponseLines }" @click="wrapResponseLines = !wrapResponseLines"><WrapText :size="15" aria-hidden="true" /></button>
          <button class="icon-action-button" type="button" title="複製原始 Response Body" aria-label="複製原始 Response Body" :disabled="!response || Boolean(errorText)" @click="copyResponseBody"><Copy :size="15" aria-hidden="true" /></button></div>
        </div>
        <nav class="tabs response-tabs" role="tablist" aria-label="Response 分頁" @keydown="handleTabKeydown">
          <button
            v-for="tab in responseTabs"
            :key="tab.key"
            class="tab"
            :class="{ active: activeResponseTab === tab.key }"
            type="button"
            role="tab"
            :id="`response-tab-${tab.key}`"
            :aria-selected="activeResponseTab === tab.key"
            :tabindex="activeResponseTab === tab.key ? 0 : -1"
            aria-controls="response-content"
            @click="selectResponseTab(tab.key)"
          >
            {{ tab.label }}
          </button>
        </nav>
        <div id="response-content" class="response-content" :class="{ 'wrap-lines': wrapResponseLines }" role="tabpanel" :aria-labelledby="`response-tab-${activeResponseTab}`">
        <div v-if="activeResponseTab === 'body' && !response && !errorText && !cancellationText" class="response-empty-state" :class="{ pending: saving || sending }">
          <LoaderCircle v-if="saving || sending" class="spin" :size="30" aria-hidden="true" /><Inbox v-else :size="32" aria-hidden="true" />
          <strong>{{ saving ? '正在儲存 Request' : sending ? '正在等待回應' : '準備接收回應' }}</strong>
          <span>{{ saving || sending ? batchRequestSummary : '尚無 Response' }}</span>
        </div>
        <pre
          v-else-if="activeResponseTab === 'body'"
          class="json-viewer"
          :class="{ 'is-empty': !response && !errorText && !cancellationText }"
          v-html="highlightedResponseBody"
        ></pre>
        <pre v-else-if="activeResponseTab === 'headers'">{{ responseHeaders }}</pre>
        <div v-else-if="activeResponseTab === 'batch'" class="batch-results" :class="{ 'has-history': selectedRequestId }">
          <div v-if="!batchRun" class="batch-empty-state">
            <Timer :size="22" aria-hidden="true" />
            <span>尚無{{ batchProtocolLabel }}批次執行結果</span>
          </div>
          <template v-else>
            <header class="batch-results-head">
              <div>
                <strong>Batch #{{ batchRun.id }}</strong>
                <span :class="['batch-status', batchStatusClass(batchRun.status)]">{{ batchStatusLabel(batchRun.status) }}</span>
              </div>
              <button
                v-if="batchIsRunning"
                class="cancel-button compact-danger-button"
                type="button"
                :disabled="batchCancelling"
                @click="cancelBatchRun"
              ><X :size="16" aria-hidden="true" />{{ batchCancelling ? '取消中' : '取消批次' }}</button>
              <button v-else class="icon-action-button" type="button" title="重新整理批次結果" aria-label="重新整理批次結果" @click="refreshBatchRun"><RefreshCw :size="16" aria-hidden="true" /></button>
            </header>
            <div v-if="selectedRequestId" class="batch-history-bar" aria-label="目前 Request 的批次執行歷程">
              <label>
                執行歷程
                <select
                  :value="String(batchRun.id)"
                  :disabled="batchRunHistoryLoading || !batchRunHistory.length"
                  @change="selectBatchRunFromHistory($event.target.value)"
                >
                  <option v-for="run in batchRunHistory" :key="run.id" :value="String(run.id)">
                    {{ batchHistoryLabel(run) }}
                  </option>
                </select>
              </label>
              <div class="batch-history-actions">
                <span>{{ batchRunHistoryTotal }} 次</span>
                <button class="icon-action-button" type="button" title="匯出目前 Batch 為 CSV" aria-label="匯出目前 Batch 為 CSV" :disabled="batchExporting" @click="exportBatchRunCsv"><Download :size="16" aria-hidden="true" /></button>
                <button class="icon-action-button danger-icon-button" type="button" title="清除本 Request 的已完成 Batch 記錄" aria-label="清除本 Request 的已完成 Batch 記錄" :disabled="batchClearing" @click="clearCompletedBatchRuns"><Trash2 :size="16" aria-hidden="true" /></button>
                <button class="icon-action-button" type="button" title="較新的批次紀錄" aria-label="較新的批次紀錄" :disabled="!batchHistoryHasPrevious || batchRunHistoryLoading" @click="changeBatchHistoryPage(-1)"><ChevronLeft :size="16" aria-hidden="true" /></button>
                <button class="icon-action-button" type="button" title="較舊的批次紀錄" aria-label="較舊的批次紀錄" :disabled="!batchHistoryHasNext || batchRunHistoryLoading" @click="changeBatchHistoryPage(1)"><ChevronRight :size="16" aria-hidden="true" /></button>
              </div>
            </div>
            <div class="batch-metrics" aria-label="批次執行統計">
              <span><b>{{ batchRun.totalCount }}</b>已排程</span>
              <span><b>{{ batchRun.dispatchedCount }}</b>已送出</span>
              <span><b>{{ batchRun.inProgressCount }}</b>進行中</span>
              <span class="metric-success"><b>{{ batchRun.successCount }}</b>成功</span>
              <span class="metric-failed"><b>{{ batchRun.failedCount }}</b>失敗</span>
              <span><b>{{ batchRun.cancelledCount }}</b>取消</span>
              <span><b>{{ batchRun.notDispatchedCount }}</b>未送出</span>
              <span><b>{{ formatMillis(batchRun.durationMillis) }}</b>總耗時</span>
              <span><b>{{ formatMillis(batchRun.averageResponseMillis) }}</b>平均回應</span>
              <span><b>{{ formatMillis(batchRun.fastestResponseMillis) }}</b>最快回應</span>
              <span><b>{{ formatMillis(batchRun.slowestResponseMillis) }}</b>最慢回應</span>
            </div>
            <div class="batch-result-content">
              <div class="batch-items-table" role="list" aria-label="批次項目結果">
                <button
                  v-for="item in batchItems"
                  :key="item.id"
                  class="batch-item-row"
                  :class="{ active: selectedBatchItemId === item.id }"
                  type="button"
                  role="listitem"
                  @click="selectedBatchItemId = selectedBatchItemId === item.id ? null : item.id"
                >
                  <span>#{{ item.sequenceNumber }}</span>
                  <span :class="['batch-status', batchStatusClass(item.status)]">{{ batchStatusLabel(item.status) }}</span>
                  <span>{{ item.statusCode || '-' }}</span>
                  <span>{{ formatMillis(item.durationMillis) }}</span>
                  <span>{{ item.sizeBytes == null ? '-' : `${item.sizeBytes} B` }}</span>
                </button>
              </div>
              <div v-if="batchItemsTotal" class="batch-items-pagination" aria-label="批次項目結果分頁">
                <span>{{ batchItemsPageRange }}</span>
                <div>
                  <button class="icon-action-button" type="button" title="較前一頁批次項目" aria-label="較前一頁批次項目" :disabled="!batchItemsHasPrevious || batchPolling" @click="changeBatchItemsPage(-1)"><ChevronLeft :size="16" aria-hidden="true" /></button>
                  <button class="icon-action-button" type="button" title="較後一頁批次項目" aria-label="較後一頁批次項目" :disabled="!batchItemsHasNext || batchPolling" @click="changeBatchItemsPage(1)"><ChevronRight :size="16" aria-hidden="true" /></button>
                </div>
              </div>
              <section v-if="selectedBatchItem" class="batch-item-detail" aria-label="批次項目詳細結果">
                <div class="batch-item-detail-head">
                  <strong>#{{ selectedBatchItem.sequenceNumber }} {{ selectedBatchItem.statusCode || selectedBatchItem.status }}</strong>
                  <span>{{ selectedBatchItem.reasonPhrase || selectedBatchItem.statusDescription || selectedBatchItem.errorMessage || '' }}</span>
                  <span>發送：{{ formatDateTime(selectedBatchItem.startedAt) || '-' }}　完成：{{ formatDateTime(selectedBatchItem.completedAt) || '-' }}</span>
                </div>
                <div class="batch-item-detail-body">
                  <pre>{{ batchItemMetadata(selectedBatchItem) }}</pre>
                  <pre>{{ selectedBatchItem.responseBodyPreview || selectedBatchItem.errorMessage || '尚無 Response Body' }}</pre>
                  <pre v-if="selectedBatchItem.decodedPayloads?.length">{{ batchItemDecodedPayloads(selectedBatchItem) }}</pre>
                </div>
              </section>
            </div>
          </template>
        </div>
        <div v-else-if="activeResponseTab === 'decoded'" class="decoded-response" :class="{ 'grpc-bur-decoded': requestType === 'GRPC_BUR', 'has-auto-bur': requestType === 'GRPC' && grpcDecodedPayloads.length }">
          <div v-if="requestType === 'GRPC_BUR'" class="decoded-result-list">
            <p v-if="!grpcBurDecodedPayloads.length" class="empty-text">尚無 gRPC BUR 解碼結果</p>
            <article
              v-for="payload in grpcBurDecodedPayloads"
              :key="payload.key"
              class="decoded-result"
              :class="{ failed: payload.error }"
            >
              <div class="decoded-result-head">
                <strong>payload {{ payload.key }}</strong>
                <span>{{ payload.charsets }} / {{ payload.format }} / {{ payload.length }} bytes</span>
              </div>
              <pre>{{ payload.error || payload.text }}</pre>
            </article>
          </div>
          <template v-else>
            <div v-if="requestType === 'GRPC' && grpcDecodedPayloads.length" class="decoded-result-list auto-bur-decoded-result-list">
              <h3 class="pane-title">BUR / UTF-8</h3>
              <article
                v-for="payload in grpcDecodedPayloads"
                :key="`bur-${payload.key}`"
                class="decoded-result"
                :class="{ failed: payload.error }"
              >
                <div class="decoded-result-head">
                  <strong>payload {{ payload.key }}</strong>
                  <span>{{ payload.charsets }} / {{ payload.format }} / {{ payload.length }} bytes</span>
                </div>
                <pre>{{ payload.error || payload.text }}</pre>
              </article>
            </div>
            <div class="decode-config">
              <div class="decode-help">
                使用 JSON path 指定 base64 欄位，例如 <code>data.payload</code>、<code>items[0].body</code>、<code>items[*].body</code>。
              </div>
              <div class="key-value-header decode-header">
                <span></span>
                <span>JSON Path</span>
                <span>Label</span>
                <span></span>
              </div>
              <div v-for="row in responseDecodeRows" :key="row.id" class="key-value-row decode-row">
                <input v-model="row.enabled" type="checkbox" aria-label="啟用解碼欄位" />
                <input v-model="row.name" aria-label="Response JSON path" placeholder="data.payload" />
                <input v-model="row.value" aria-label="Decoded label" placeholder="顯示名稱，可留空" />
                <button class="icon-danger-button" type="button" title="刪除解碼欄位" aria-label="刪除解碼欄位" @click="removeResponseDecodeRow(row.id)"><Trash2 :size="16" aria-hidden="true" /></button>
              </div>
              <button class="secondary-button add-row-button" type="button" @click="addResponseDecodeRow"><Plus :size="16" aria-hidden="true" />新增欄位</button>
            </div>
            <div class="decoded-result-list">
              <p v-if="!decodedResponseResults.length" class="empty-text">尚無解碼結果</p>
              <article
                v-for="result in decodedResponseResults"
                :key="`${result.configPath}-${result.matchPath}`"
                class="decoded-result"
                :class="{ failed: result.error }"
              >
                <div class="decoded-result-head">
                  <strong>{{ result.label }}</strong>
                  <span>{{ result.matchPath }}</span>
                </div>
                <pre>{{ result.error || result.decoded }}</pre>
              </article>
            </div>
          </template>
        </div>
        <div v-else-if="activeResponseTab === 'history'" class="history-list">
          <div class="history-actions">
            <button class="secondary-button" type="button" :disabled="loadingHistory" @click="loadHistory">
              {{ loadingHistory ? '載入中' : '重新整理' }}
            </button>
          </div>
          <p v-if="!historyItems.length" class="empty-text">尚無執行紀錄</p>
          <button
            v-for="item in historyItems"
            :key="item.id"
            class="history-item"
            type="button"
            :title="`${item.method} ${item.url}`"
            @click="loadHistoryItem(item)"
          >
            <span class="history-method">{{ item.method }}</span>
            <span class="history-url">{{ item.url }}</span>
            <span class="history-status" :class="{ failed: !item.success }">
              {{ item.success ? item.statusCode : 'ERR' }}
            </span>
            <span class="history-time">{{ formatDateTime(item.createdAt) }}</span>
          </button>
        </div>
        <pre v-else>{{ responseInfo }}</pre>
        </div>
      </section>
    </section>
    <div v-if="showBatchRunner" class="modal-backdrop" @pointerdown="trackModalBackdropPointerDown" @pointerup.self="dismissModalOnBackdropPointerUp($event, closeBatchRunner)">
      <section v-workspace-dialog="closeBatchRunner" class="batch-runner-modal" role="dialog" aria-modal="true" aria-labelledby="batch-runner-title">
        <header class="environment-modal-head">
          <div>
            <h2 id="batch-runner-title">{{ batchProtocolLabel }}批次執行</h2>
            <p>{{ batchRequestSummary }}</p>
          </div>
          <button class="icon-action-button" type="button" title="關閉" aria-label="關閉" @click="closeBatchRunner"><X :size="18" aria-hidden="true" /></button>
        </header>
        <div class="batch-mode-control" role="group" aria-label="批次執行模式">
          <button type="button" :class="{ active: batchMode === 'CONCURRENCY' }" @click="batchMode = 'CONCURRENCY'">並行</button>
          <button type="button" :class="{ active: batchMode === 'RESPONSE_INTERVAL' }" @click="batchMode = 'RESPONSE_INTERVAL'">回應後間隔</button>
          <button type="button" :class="{ active: batchMode === 'DEADLINE' }" @click="batchMode = 'DEADLINE'">完成期限</button>
        </div>
        <div class="batch-runner-fields">
          <label>
            總筆數
            <input v-model.number="batchTotalCount" type="number" min="1" />
          </label>
          <label v-if="batchMode !== 'RESPONSE_INTERVAL'">
            最大同時執行數
            <input v-model.number="batchMaxConcurrency" type="number" min="1" max="100" />
          </label>
          <label v-if="batchMode === 'RESPONSE_INTERVAL'">
            回應後間隔（ms）
            <input v-model.number="batchIntervalMillis" type="number" min="0" max="300000" />
          </label>
          <label v-if="batchMode === 'DEADLINE'">
            完成期限（ms）
            <input v-model.number="batchDeadlineMillis" type="number" min="1000" max="3600000" />
          </label>
        </div>
        <label v-if="activeFieldRules.length" class="batch-basic-label-option">
          <input v-model="batchUseFieldRules" type="checkbox" />
          <span>
            <strong>套用欄位規則</strong>
            <small>依目前啟用規則處理；第 N 筆遞增 N。</small>
          </span>
        </label>
        <footer class="collection-rename-actions">
          <span v-if="batchStartError" class="batch-form-error">{{ batchStartError }}</span>
          <span></span>
          <button class="secondary-button" type="button" :disabled="batchStarting" @click="closeBatchRunner">取消</button>
          <button class="primary-button" type="button" :disabled="batchStarting" @click="startBatchRun">
            <Timer :size="16" aria-hidden="true" />{{ batchStarting ? '建立中' : '開始批次' }}
          </button>
        </footer>
      </section>
    </div>
    <div v-if="showRawHeadersImport" class="modal-backdrop" @pointerdown="trackModalBackdropPointerDown" @pointerup.self="dismissModalOnBackdropPointerUp($event, closeRawHeadersImport)">
      <section v-workspace-dialog="closeRawHeadersImport" class="raw-headers-modal" role="dialog" aria-modal="true" aria-labelledby="raw-headers-title">
        <header class="environment-modal-head">
          <h2 id="raw-headers-title">匯入 Raw Headers</h2>
          <button class="icon-action-button" type="button" title="關閉" aria-label="關閉" @click="closeRawHeadersImport"><X :size="18" aria-hidden="true" /></button>
        </header>
        <div class="raw-headers-content">
          <label class="environment-name-field">
            Raw Headers
            <textarea v-model="rawHeadersText" class="raw-headers-input" aria-label="Raw Headers" data-dialog-autofocus
              spellcheck="false" autocomplete="off" autocapitalize="off" autocorrect="off" placeholder="Accept: application/json&#10;Authorization: Bearer ..."></textarea>
          </label>
          <div class="raw-headers-mode" role="group" aria-label="Header 匯入方式">
            <label><input v-model="rawHeadersMode" type="radio" value="merge" />合併</label>
            <label><input v-model="rawHeadersMode" type="radio" value="replace" />取代全部</label>
            <span v-if="rawHeadersMode === 'replace'" class="raw-headers-replace-warning">將取代目前 {{ rawHeadersExistingCount }} 筆</span>
          </div>
          <div class="raw-headers-counts" aria-live="polite" aria-atomic="true">
            <span>有效 {{ rawHeadersPreview.headers.length }}</span>
            <span>略過 {{ rawHeadersPreview.ignored.length }}</span>
            <span :class="{ 'raw-headers-error': rawHeadersPreview.errors.length }">錯誤 {{ rawHeadersPreview.errors.length }}</span>
          </div>
          <ul v-if="rawHeadersPreview.errors.length" class="raw-headers-errors" role="alert">
            <li v-for="error in rawHeadersPreview.errors" :key="error.line">第 {{ error.line }} 列：{{ error.message }}</li>
          </ul>
          <details v-if="rawHeadersPreview.ignored.length" class="raw-headers-skipped">
            <summary>略過 {{ rawHeadersPreview.ignored.length }} 筆</summary>
            <ul><li v-for="entry in rawHeadersPreview.ignored" :key="entry.line">第 {{ entry.line }} 列 · {{ entry.name }} · {{ entry.reason }}</li></ul>
          </details>
          <div v-if="rawHeadersPreview.headers.length" class="raw-headers-preview" aria-label="Header 匯入預覽">
            <table>
              <thead><tr><th scope="col">Key</th><th scope="col">Value</th></tr></thead>
              <tbody><tr v-for="(header, index) in rawHeadersPreview.headers" :key="index"><td>{{ header.name }}</td><td>{{ header.value }}</td></tr></tbody>
            </table>
          </div>
        </div>
        <footer class="collection-rename-actions">
          <button class="secondary-button" type="button" @click="closeRawHeadersImport">取消</button>
          <button class="primary-button" type="button" :disabled="!canImportRawHeaders" @click="importRawHeaders">
            <Check :size="16" aria-hidden="true" />{{ rawHeadersMode === 'replace' ? '取代全部' : '匯入' }} {{ rawHeadersPreview.headers.length }} 筆
          </button>
        </footer>
      </section>
    </div>
    <div v-if="showCurlDialog" class="modal-backdrop" @pointerdown="trackModalBackdropPointerDown" @pointerup.self="dismissModalOnBackdropPointerUp($event, closeCurlDialog)">
      <section v-workspace-dialog="closeCurlDialog" class="curl-modal" role="dialog" aria-modal="true" aria-labelledby="curl-dialog-title">
        <header class="environment-modal-head">
          <div>
            <h2 id="curl-dialog-title">產生 cURL</h2>
            <p>依目前 HTTP Request 產生可複製的指令。</p>
          </div>
          <button class="icon-action-button" type="button" title="關閉" aria-label="關閉" @click="closeCurlDialog"><X :size="18" aria-hidden="true" /></button>
        </header>
        <div class="curl-shell-control" role="group" aria-label="cURL 指令格式">
          <button type="button" :class="{ active: curlShell === 'bash' }" @click="curlShell = 'bash'">Bash / zsh</button>
          <button type="button" :class="{ active: curlShell === 'powershell' }" @click="curlShell = 'powershell'">PowerShell</button>
        </div>
        <label class="curl-resolve-toggle">
          <input v-model="curlResolveVariables" type="checkbox" />
          套用目前 Environment
        </label>
        <p v-if="curlTemplateWarning" class="curl-template-warning">此指令保留 <code v-text="'{{variable}}'"></code> 模板，Linux shell 不會自動替換；請套用目前 Environment 後再執行。</p>
        <p v-else-if="curlResolveVariables" class="curl-sensitive-warning">指令可能包含 Token、帳密或內網位址，請確認複製與分享的範圍。</p>
        <p v-if="curlPreview.error" class="batch-form-error">{{ curlPreview.error }}</p>
        <pre v-else class="curl-command-output">{{ curlPreview.command }}</pre>
        <footer class="collection-rename-actions">
          <button class="secondary-button" type="button" @click="closeCurlDialog">關閉</button>
          <button class="primary-button" type="button" :disabled="!curlPreview.command" @click="copyCurlCommand">
            <Copy :size="16" aria-hidden="true" />複製指令
          </button>
        </footer>
      </section>
    </div>
    <div v-if="showEnvironmentManager" class="modal-backdrop" @pointerdown="trackModalBackdropPointerDown" @pointerup.self="dismissModalOnBackdropPointerUp($event, closeEnvironmentManager)">
      <section v-workspace-dialog="closeEnvironmentManager" class="environment-modal" role="dialog" aria-modal="true" aria-labelledby="environment-modal-title">
        <header class="environment-modal-head">
          <div>
            <h2 id="environment-modal-title">Environment</h2>
            <p>Request 內的 <code v-text="'{{variable}}'"></code> 會在送出時替換。</p>
          </div>
          <button class="icon-action-button" type="button" title="關閉" aria-label="關閉" @click="closeEnvironmentManager"><X :size="18" aria-hidden="true" /></button>
        </header>
        <label class="environment-name-field">
          Environment 名稱
          <input v-model="environmentDraftName" aria-label="Environment 名稱" placeholder="例如 SIT、UAT、Production" />
        </label>
        <div class="environment-variable-editor">
          <div class="environment-variable-header">
            <span>Variable</span>
            <span>Value</span>
            <span></span>
          </div>
          <div v-for="variable in environmentDraftVariables" :key="variable.id" class="environment-variable-row">
            <input v-model="variable.name" aria-label="Variable 名稱" placeholder="baseUrl" />
            <input v-model="variable.value" aria-label="Variable 值" placeholder="https://example.internal" />
            <button class="icon-danger-button" type="button" title="刪除變數" aria-label="刪除變數" @click="removeEnvironmentVariable(variable.id)"><Trash2 :size="16" aria-hidden="true" /></button>
          </div>
          <button class="secondary-button add-row-button" type="button" @click="addEnvironmentVariable"><Plus :size="16" aria-hidden="true" />新增變數</button>
        </div>
        <footer class="environment-modal-actions">
          <button v-if="environmentDraftId" class="danger-button" type="button" :disabled="deletingEnvironment || savingEnvironment" @click="deleteEnvironment">
            刪除 Environment
          </button>
          <span></span>
          <button class="secondary-button" type="button" :disabled="savingEnvironment" @click="closeEnvironmentManager">取消</button>
          <button class="primary-button" type="button" :disabled="savingEnvironment" @click="saveEnvironment">
            {{ savingEnvironment ? '儲存中' : '儲存 Environment' }}
          </button>
        </footer>
      </section>
    </div>
    <div v-if="showCollectionRename" class="modal-backdrop" @pointerdown="trackModalBackdropPointerDown" @pointerup.self="dismissModalOnBackdropPointerUp($event, closeCollectionRename)">
      <section v-workspace-dialog="closeCollectionRename" class="collection-rename-modal" role="dialog" aria-modal="true" aria-labelledby="collection-rename-title">
        <header class="environment-modal-head">
          <div>
            <h2 id="collection-rename-title">重新命名 Collection</h2>
            <p>{{ collectionRenameDraft?.name }}</p>
          </div>
          <button class="icon-action-button" type="button" title="關閉" aria-label="關閉" @click="closeCollectionRename"><X :size="18" aria-hidden="true" /></button>
        </header>
        <label class="environment-name-field">
          Collection 名稱
          <input v-model="collectionRenameValue" aria-label="Collection 名稱" maxlength="200" @keyup.enter="saveCollectionRename" />
        </label>
        <footer class="collection-rename-actions">
          <button class="secondary-button" type="button" :disabled="savingCollectionRename" @click="closeCollectionRename">取消</button>
          <button class="primary-button" type="button" :disabled="savingCollectionRename" @click="saveCollectionRename">
            {{ savingCollectionRename ? '儲存中' : '儲存' }}
          </button>
        </footer>
      </section>
    </div>
    <div v-if="showEnvironmentCopy" class="modal-backdrop" @pointerdown="trackModalBackdropPointerDown" @pointerup.self="dismissModalOnBackdropPointerUp($event, closeEnvironmentCopy)">
      <section v-workspace-dialog="closeEnvironmentCopy" class="collection-rename-modal" role="dialog" aria-modal="true" aria-labelledby="environment-copy-title">
        <header class="environment-modal-head">
          <div>
            <h2 id="environment-copy-title">複製 Environment</h2>
            <p>{{ activeEnvironment?.name }} 的變數會完整複製到新 Environment。</p>
          </div>
          <button class="icon-action-button" type="button" title="關閉" aria-label="關閉" @click="closeEnvironmentCopy"><X :size="18" aria-hidden="true" /></button>
        </header>
        <label class="environment-name-field">
          新 Environment 名稱
          <input v-model="environmentCopyName" aria-label="新 Environment 名稱" maxlength="200" @keyup.enter="copyEnvironment" />
        </label>
        <footer class="collection-rename-actions">
          <button class="secondary-button" type="button" :disabled="copyingEnvironment" @click="closeEnvironmentCopy">取消</button>
          <button class="primary-button" type="button" :disabled="copyingEnvironment" @click="copyEnvironment">
            {{ copyingEnvironment ? '複製中' : '建立副本' }}
          </button>
        </footer>
      </section>
    </div>
  </main>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  Archive,
  ArrowDownToLine,
  Binary,
  Braces,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ClipboardPaste,
  Cookie,
  Copy,
  Download,
  Eye,
  EyeOff,
  FileCode2,
  FileText,
  Folder,
  FolderPlus,
  GripVertical,
  Globe,
  Inbox,
  Layers,
  ListFilter,
  LoaderCircle,
  Moon,
  MoreHorizontal,
  Pencil,
  PanelLeft,
  Plus,
  RadioTower,
  RefreshCw,
  Save,
  Search,
  Send,
  Settings,
  Sun,
  Terminal,
  TableProperties,
  Trash2,
  Timer,
  Upload,
  WrapText,
  X,
} from '@lucide/vue'
import { buildCurlCommand as createCurlCommand, hasCurlTemplateVariables } from './curl-command.mjs'
import { formatJsonSource, renderJsonSource, utf8SourceRanges } from './json-source.mjs'
import { prepareFieldRuleDispatch } from './request-preparation.mjs'
import GrpcFixedWidthEditor from './GrpcFixedWidthEditor.vue'
import TextFormatManager from './TextFormatManager.vue'
import { applyTextFormat, emptyFixedWidth, fixedWidthSourceBody, LABEL_TEXT_LAYOUT, restoreFixedWidth, textDefinitions } from './fixed-width.mjs'
import { activeCookieRows, cookieRowError, isCookieHeader, serializeCookieRows, withRequestCookies } from './request-cookies.mjs'
import { combineRawHeaders, parseRawHeaders } from './raw-headers.mjs'
import postBubiLogo from './assets/post-bubi-logo.png'
import { copyText, filterCollections, handleTabKeydown, workspaceDialog as vWorkspaceDialog } from './workspace-ui.mjs'

const SIDEBAR_COLLAPSE_THRESHOLD = 180
const SIDEBAR_COLLAPSED_WIDTH = 64
const BATCH_HISTORY_PAGE_SIZE = 20
const BATCH_ITEM_PAGE_SIZE = 100

const baseRequestTabs = [
  { key: 'params', label: 'Params', icon: ListFilter },
  { key: 'headers', label: 'Headers', icon: Layers },
  { key: 'cookies', label: 'Cookies', icon: Cookie },
  { key: 'body', label: 'Body', icon: Braces },
  { key: 'settings', label: 'Settings', icon: Settings },
]

const baseResponseTabs = [
  { key: 'body', label: 'Body' },
  { key: 'headers', label: 'Headers' },
  { key: 'decoded', label: 'Decoded' },
  { key: 'info', label: 'Info' },
  { key: 'history', label: 'History' },
]

const collections = ref([])
const collectionSearch = ref('')
const mobileNavigationOpen = ref(false)
const visibleCollections = computed(() => filterCollections(collections.value, collectionSearch.value))
const protos = ref([])
const environments = ref([])
const activeEnvironmentId = ref('')
const showCollectionRename = ref(false)
const collectionRenameDraft = ref(null)
const collectionRenameValue = ref('')
const savingCollectionRename = ref(false)
const showEnvironmentManager = ref(false)
const environmentMenuOpen = ref(false)
const environmentDraftId = ref(null)
const environmentDraftName = ref('')
const environmentDraftVariables = ref([newNameValueRow()])
const savingEnvironment = ref(false)
const deletingEnvironment = ref(false)
const showEnvironmentCopy = ref(false)
const environmentCopyName = ref('')
const copyingEnvironment = ref(false)
const showBatchRunner = ref(false)
const showCurlDialog = ref(false)
const showRawHeadersImport = ref(false)
const rawHeadersText = ref('')
const rawHeadersMode = ref('merge')
let rawHeadersRequestId = null
const curlShell = ref('bash')
const curlResolveVariables = ref(false)
const batchMode = ref('CONCURRENCY')
const batchTotalCount = ref(1)
const batchMaxConcurrency = ref(1)
const batchIntervalMillis = ref(0)
const batchDeadlineMillis = ref(30000)
const batchUseFieldRules = ref(true)
const batchStarting = ref(false)
const batchCancelling = ref(false)
const batchClearing = ref(false)
const batchExporting = ref(false)
const batchStartError = ref('')
const batchRun = ref(null)
const batchItems = ref([])
const batchItemsPage = ref(0)
const batchItemsTotal = ref(0)
const selectedBatchItemId = ref(null)
const batchPolling = ref(false)
const batchRunHistory = ref([])
const batchRunHistoryPage = ref(0)
const batchRunHistoryTotal = ref(0)
const batchRunHistoryLoading = ref(false)
const selectedCollectionId = ref(null)
const selectedFolderId = ref(null)
const selectedRequestId = ref(null)
const selectedProto = ref(null)
const selectedProtoInspect = ref(null)
const protoPanelExpanded = ref(true)
const requestName = ref('健康檢查')
const requestType = ref('HTTP')
const method = ref('GET')
const url = ref('http://localhost:18080/api/health')
const grpcHost = ref('localhost')
const grpcPort = ref('50051')
const grpcServiceName = ref('')
const grpcMethodName = ref('')
const grpcProtoId = ref('')
const grpcMetadataText = ref('')
const grpcBodyText = ref('{}')
const grpcPlaintext = ref(true)
const grpcIgnoreTlsVerification = ref(false)
const grpcEncodePayloadDataBase64 = ref(false)
const grpcFixedWidth = ref(emptyFixedWidth())
const formatPage = ref(window.location.hash === '#/formats')
const textFormatManager = ref(null)
const textFormatSeed = ref(null)
const textFormatOptions = ref([])
const fixedLabelDefinition = ref(null)
const grpcBodyView = ref('json')
const grpcFixedWidthPreview = ref(null)
const grpcFixedWidthError = ref('')
const grpcFixedWidthLoading = ref(false)
const showFixedWidthEditor = computed(() => requestType.value === 'GRPC' && grpcFixedWidth.value.enabled && grpcBodyView.value === 'fields')
const grpcBurHost = ref('10.1.11.34')
const grpcBurPort = ref('50003')
const grpcBurMetadataText = ref('')
const grpcBurProtoId = ref('')
const grpcBurTcpipHeaderHex = ref('0F 0F 0F 00 02 65 01 F0 F0 F0 0B 0F')
const grpcBurMcsHeader = ref('')
const grpcBurMessageLayout = ref('MCS')
const grpcBurTotaBoxHex = ref('00 00 00 00 00 00')
const grpcBurAutoUpdateTcpipLength = ref(false)
const grpcBurBasicLabel = ref('983000020260708000000000000000  00  NM00100S00                    000000000000000000000080000000000000000000  000                00000000  0   000000000000000')
const grpcBurTextArea = ref('yoman   00000000000000123         4000000')
const grpcBurBasicLabelLength = ref(158)
const grpcBurTextAreaLength = ref(0)
const grpcBurPadTextAreaRight = ref(true)
const grpcBurPlaintext = ref(true)
const grpcBurIgnoreTlsVerification = ref(false)
const grpcBurIncrementBasicLabelSequence = ref(false)
const grpcBurFillBasicLabelDayOfMonth = ref(false)
const fieldRules = ref([])
const grpcBurPreview = ref(null)
const paramsText = ref('')
const headersText = ref('Accept=application/json')
const headerRows = ref([newNameValueRow('Accept', 'application/json')])
const enabledHeaderCount = computed(() => headerRows.value.filter((row) => row.enabled && row.name.trim()).length)
const cookieRows = ref([])
const cookieValuesVisible = ref(false)
const enabledCookies = computed(() => activeCookieRows(cookieRows.value))
const cookieRowErrors = computed(() => cookieRows.value.map((row) => cookieRowError(row)))
const cookieHeaderOverridden = computed(() => enabledCookies.value.length > 0
  && headerRows.value.some((row) => row.enabled && isCookieHeader(row)))
const bodyType = ref('none')
const bodyText = ref('{\n  "name": "Post Bubi"\n}')
const formDataParts = ref([newFormDataPart()])
const responseDecodeRows = ref([newNameValueRow()])
const timeoutMillis = ref(30000)
const followRedirects = ref(true)
const ignoreSslVerification = ref(true)
const activeRequestTab = ref('params')
const requestTabs = computed(() => baseRequestTabs.filter((tab) => tab.key !== 'cookies' || requestType.value === 'HTTP'))
watch(activeRequestTab, () => { cookieValuesVisible.value = false })
watch(requestType, (type) => {
  if (type !== 'HTTP' && activeRequestTab.value === 'cookies') activeRequestTab.value = 'headers'
})
const activeResponseTab = ref('body')
const wrapResponseLines = ref(false)
const loadingCollections = ref(false)
const loadingHistory = ref(false)
const saving = ref(false)
const deleting = ref(false)
const deletingCollection = ref(false)
const deletingFolder = ref(false)
const sending = ref(false)
const preparingRequest = ref(false)
const cancelling = ref(false)
const activeExecution = ref(null)
const response = ref(null)
const errorText = ref('')
const cancellationText = ref('')
const workspaceStatus = ref('')
const historyItems = ref([])
const themeMode = ref('light')
const savedEditorState = ref('')
const draggingTreeItem = ref(null)
const treeDropTarget = ref('')
const draggingHeaderRowId = ref('')
const headerDropTargetId = ref('')
const headersExpanded = ref(true)
const openTreeMenu = ref('')
const collapsedCollectionIds = ref(new Set())
const responseCacheByRequestId = new Map()
const responseHeight = ref(380)
const resizingResponse = ref(false)
const responseResizeStart = ref(null)
const panelElement = ref(null)
const sidebarWidth = ref(286)
const sidebarCollapsed = ref(false)
const resizingSidebar = ref(false)
const sidebarResizeStart = ref(null)
let protoPanelPreferenceLoaded = false
let batchPollTimer = null
let batchRunHistoryLoadSequence = 0
let modalBackdropPointerDown = false

const grpcTarget = computed({
  get() {
    return `${grpcHost.value}:${grpcPort.value}`
  },
  set(value) {
    const separator = value.lastIndexOf(':')
    grpcHost.value = separator < 0 ? value : value.slice(0, separator)
    grpcPort.value = separator < 0 ? '50051' : (value.slice(separator + 1) || '50051')
  },
})

const grpcFullMethod = computed({
  get() {
    return grpcServiceName.value && grpcMethodName.value ? `${grpcServiceName.value}/${grpcMethodName.value}` : ''
  },
  set(value) {
    const [service, methodName] = value.split('/')
    grpcServiceName.value = service || ''
    grpcMethodName.value = methodName || ''
  },
})

const grpcBurTarget = computed({
  get() {
    return `${grpcBurHost.value}:${grpcBurPort.value}`
  },
  set(value) {
    const separator = value.lastIndexOf(':')
    grpcBurHost.value = separator < 0 ? value : value.slice(0, separator)
    grpcBurPort.value = separator < 0 ? '50003' : (value.slice(separator + 1) || '50003')
  },
})

const activeBodyText = computed({
  get() {
    return requestType.value === 'GRPC' ? grpcBodyText.value : bodyText.value
  },
  set(value) {
    if (requestType.value === 'GRPC') {
      grpcBodyText.value = value
    } else {
      bodyText.value = value
    }
  },
})

const isJsonBodyEditor = computed(() => requestType.value === 'GRPC' || (requestType.value === 'HTTP' && bodyType.value === 'json'))

const highlightedBodyText = computed(() => highlightRequestBody())

const highlightedGrpcBurBasicLabel = computed(() => highlightGrpcBurBasicLabel())

const activeFieldRules = computed(() => fieldRules.value.filter((rule) => rule.enabled))

const httpJsonFieldOptions = computed(() => requestType.value === 'HTTP' && bodyType.value === 'json'
  ? collectHttpJsonFieldOptions(bodyText.value)
  : [])

const responseTabs = computed(() => supportsBatch()
  ? [...baseResponseTabs.slice(0, 2), { key: 'batch', label: 'Batch' }, ...baseResponseTabs.slice(2)]
  : baseResponseTabs)

const grpcBurDecodedResponseResults = computed(() => decodeGrpcBurResponseFields())

const grpcDecodedResponseResults = computed(() => decodeGrpcPayloadResponseFields(grpcDecodedPayloads.value))

const responseBodyDecodedResults = computed(() => {
  if (requestType.value === 'GRPC_BUR') return grpcBurDecodedResponseResults.value
  if (requestType.value === 'GRPC') return [...decodedResponseResults.value, ...grpcDecodedResponseResults.value]
  return decodedResponseResults.value
})

const decodedResponseMap = computed(() => {
  const entries = responseBodyDecodedResults.value
    .filter((result) => !result.error)
    .map((result) => [result.matchPath, result])
  return new Map(entries)
})

const highlightedResponseBody = computed(() => highlightResponseBody())

const grpcBurPreviewText = computed(() => {
  if (!grpcBurPreview.value) {
    return '尚未產生 preview。'
  }
  return JSON.stringify(grpcBurPreview.value, null, 2)
})

const grpcBurDecodedPayloads = computed(() => response.value?.decodedPayloads || [])

const grpcDecodedPayloads = computed(() => response.value?.decodedPayloads || [])

const panelStyle = computed(() => ({
  '--response-height': `${responseHeight.value}px`,
}))

const workspaceStyle = computed(() => ({
  '--sidebar-width': `${sidebarCollapsed.value ? SIDEBAR_COLLAPSED_WIDTH : sidebarWidth.value}px`,
}))

const batchIsRunning = computed(() => batchRun.value?.status === 'RUNNING')

const batchHistoryHasPrevious = computed(() => batchRunHistoryPage.value > 0)

const batchHistoryHasNext = computed(() => (batchRunHistoryPage.value + 1) * BATCH_HISTORY_PAGE_SIZE < batchRunHistoryTotal.value)

const batchItemsHasPrevious = computed(() => batchItemsPage.value > 0)

const batchItemsHasNext = computed(() => (batchItemsPage.value + 1) * BATCH_ITEM_PAGE_SIZE < batchItemsTotal.value)

const batchItemsPageRange = computed(() => {
  if (!batchItemsTotal.value) {
    return '0 筆'
  }
  const start = batchItemsPage.value * BATCH_ITEM_PAGE_SIZE + 1
  const end = Math.min(start + batchItems.value.length - 1, batchItemsTotal.value)
  return `${start}-${end} / ${batchItemsTotal.value} 筆`
})

const displayingBatch = computed(() => supportsBatch() && activeResponseTab.value === 'batch')

const batchProtocolLabel = computed(() => ({
  HTTP: 'HTTP ',
  GRPC: 'gRPC ',
  GRPC_BUR: 'gRPC BUR ',
}[requestType.value] || ''))

const batchRequestSummary = computed(() => {
  if (requestType.value === 'HTTP') return `${method.value} ${url.value}`
  if (requestType.value === 'GRPC') return `${grpcTarget.value} · ${grpcFullMethod.value || '尚未指定 Method'}`
  return `${grpcBurTarget.value} · Service/rpcPeriphery`
})

const curlPreview = computed(() => {
  if (!showCurlDialog.value) return { command: '', error: '' }
  try {
    const payload = httpExecutionPayload(curlResolveVariables.value ? resolveExecutionPayload : undefined)
    return { command: createCurlCommand(payload, curlShell.value), error: '' }
  } catch (error) {
    return { command: '', error: readableError(error) }
  }
})

const curlTemplateWarning = computed(() => !curlResolveVariables.value
  && hasCurlTemplateVariables(curlPreview.value.command))

const rawHeadersPreview = computed(() => parseRawHeaders(showRawHeadersImport.value ? rawHeadersText.value : ''))
const canImportRawHeaders = computed(() => rawHeadersPreview.value.headers.length > 0 && !rawHeadersPreview.value.errors.length)
const rawHeadersExistingCount = computed(() => headerRows.value.filter((row) => row.name.trim()).length)

const selectedBatchItem = computed(() => {
  return batchItems.value.find((item) => item.id === selectedBatchItemId.value) || null
})

const hasUnsavedChanges = computed(() => savedEditorState.value !== snapshotEditorState())

const responseSummary = computed(() => {
  if (displayingBatch.value && batchRun.value) {
    return `批次${batchStatusLabel(batchRun.value.status)} · ${batchRun.value.totalCount} 筆`
  }
  if (sending.value) return '送出中'
  if (cancellationText.value) return '已取消'
  if (errorText.value) return '錯誤'
  if (!response.value) return '尚未送出'
  if (requestType.value === 'GRPC' || requestType.value === 'GRPC_BUR') {
    return `${response.value.statusCode} · ${response.value.durationMillis} ms`
  }
  return `${response.value.statusCode} ${response.value.reasonPhrase || ''} · ${response.value.durationMillis} ms · ${response.value.sizeBytes} bytes`
})

const responseSummaryClass = computed(() => ({
  pending: sending.value || (displayingBatch.value && batchIsRunning.value),
  cancelled: Boolean(cancellationText.value) || (displayingBatch.value && batchRun.value?.status === 'CANCELLED'),
  error: Boolean(errorText.value) || isResponseError(response.value) || (displayingBatch.value && batchRun.value?.status === 'DEADLINE_EXCEEDED'),
  ok: (Boolean(response.value) && !errorText.value && !isResponseError(response.value))
    || (displayingBatch.value && batchRun.value?.status === 'COMPLETED'),
}))

const responseBody = computed(() => {
  if (cancellationText.value) return cancellationText.value
  if (errorText.value) return errorText.value
  if (!response.value) return '尚未送出 request。'
  if (requestType.value === 'GRPC' || requestType.value === 'GRPC_BUR') return prettyText(response.value.body || response.value.errorMessage)
  return prettyText(response.value.body)
})

const responseHeaders = computed(() => {
  if (!response.value) return ''
  const entries = requestType.value === 'GRPC' || requestType.value === 'GRPC_BUR' ? response.value.metadata || [] : response.value.headers
  return entries
    .map((entry) => `${entry.name}: ${entry.value}`)
    .join('\n')
})

const responseInfo = computed(() => {
  if (!response.value) return ''
  if (requestType.value === 'GRPC' || requestType.value === 'GRPC_BUR') {
    return JSON.stringify({
      statusCode: response.value.statusCode,
      statusDescription: response.value.statusDescription,
      durationMillis: response.value.durationMillis,
      errorMessage: response.value.errorMessage,
      requestPreview: response.value.requestPreview || null,
    }, null, 2)
  }
  return JSON.stringify({
    statusCode: response.value.statusCode,
    reasonPhrase: response.value.reasonPhrase,
    durationMillis: response.value.durationMillis,
    sizeBytes: response.value.sizeBytes,
    bodyBase64Encoded: response.value.bodyBase64Encoded,
  }, null, 2)
})

const rawResponseBody = computed(() => {
  if (errorText.value || !response.value) {
    return ''
  }
  return requestType.value === 'GRPC' || requestType.value === 'GRPC_BUR' ? response.value.body || '' : response.value.body || ''
})

const decodedResponseResults = computed(() => decodeResponseFields())

const selectedContextLabel = computed(() => {
  const collection = collections.value.find((item) => item.id === selectedCollectionId.value)
  if (!collection) {
    return '尚未選擇 Collection'
  }
  const folder = (collection.folders || []).find((item) => item.id === selectedFolderId.value)
  if (folder) {
    return `${collection.name} / ${folder.name}`
  }
  return collection.name
})

const activeEnvironment = computed(() => {
  return environments.value.find((environment) => String(environment.id) === String(activeEnvironmentId.value)) || null
})
watch([grpcFixedWidth, grpcBodyText, activeEnvironmentId, activeEnvironment], () => {
  grpcFixedWidthPreview.value = null
  grpcFixedWidthError.value = ''
}, { deep: true })

const activeEnvironmentVariableCount = computed(() => {
  return (activeEnvironment.value?.variables || []).filter((variable) => variable.key?.trim()).length
})

initializeTheme()
markEditorSaved()

watch(selectedRequestId, () => { mobileNavigationOpen.value = false })
watch(formatPage, async (page) => { if (!page) { await nextTick(); handleViewportResize() } })
watch(mobileNavigationOpen, async (open) => {
  if (window.innerWidth > 860) return
  await nextTick()
  if (open) document.querySelector('.collection-search input')?.focus()
  else if (!document.querySelector('[role="dialog"]')) document.querySelector('.mobile-nav-toggle')?.focus()
})

onMounted(() => {
  initializePanelPreferences()
  window.addEventListener('beforeunload', warnBeforeUnload)
  window.addEventListener('hashchange', handleWorkspacePageHash)
  window.addEventListener('resize', handleViewportResize)
  document.addEventListener('click', closeTreeMenuOnOutsideClick)
  document.addEventListener('keydown', handleWorkspaceKeydown)
  loadCollections()
  loadHistory()
  loadProtos()
  loadEnvironments()
  loadFixedWidthResources()
})

onBeforeUnmount(() => {
  activeExecution.value?.controller.abort()
  stopBatchPolling()
  stopResponseResize()
  stopSidebarResize()
  window.removeEventListener('beforeunload', warnBeforeUnload)
  window.removeEventListener('hashchange', handleWorkspacePageHash)
  window.removeEventListener('resize', handleViewportResize)
  document.removeEventListener('click', closeTreeMenuOnOutsideClick)
  document.removeEventListener('keydown', handleWorkspaceKeydown)
})

function initializeTheme() {
  const savedTheme = window.localStorage.getItem('post-bubi-theme')
  setTheme(savedTheme === 'dark' ? 'dark' : 'light')
}

function handleViewportResize() {
  if (!formatPage.value) responseHeight.value = clampResponseHeight(responseHeight.value)
  sidebarWidth.value = clampSidebarWidth(sidebarWidth.value)
  if (window.innerWidth > 860) mobileNavigationOpen.value = false
}

function setTheme(theme) {
  themeMode.value = theme === 'dark' ? 'dark' : 'light'
  document.documentElement.dataset.theme = themeMode.value
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', themeMode.value === 'dark' ? '#1b1c20' : '#ffffff')
  window.localStorage.setItem('post-bubi-theme', themeMode.value)
}

function initializePanelPreferences() {
  const savedResponseHeight = window.localStorage.getItem('post-bubi-response-height')
  if (savedResponseHeight !== null && Number.isFinite(Number(savedResponseHeight))) {
    responseHeight.value = clampResponseHeight(savedResponseHeight)
  }
  headersExpanded.value = window.localStorage.getItem('post-bubi-headers-expanded') !== 'false'
  const savedSidebarWidth = window.localStorage.getItem('post-bubi-sidebar-width')
  if (savedSidebarWidth !== null && Number.isFinite(Number(savedSidebarWidth))) {
    sidebarWidth.value = clampSidebarWidth(savedSidebarWidth)
  }
  sidebarCollapsed.value = window.localStorage.getItem('post-bubi-sidebar-collapsed') === 'true'
  try {
    const savedCollapsedCollections = JSON.parse(window.localStorage.getItem('post-bubi-collapsed-collections') || '[]')
    if (Array.isArray(savedCollapsedCollections)) {
      collapsedCollectionIds.value = new Set(savedCollapsedCollections.filter((id) => Number.isInteger(id)))
    }
  } catch {
    window.localStorage.removeItem('post-bubi-collapsed-collections')
  }
}

function startSidebarResize(event) {
  if (!supportsSidebarResize()) {
    return
  }
  resizingSidebar.value = true
  sidebarResizeStart.value = {
    x: event.clientX,
    width: sidebarCollapsed.value ? SIDEBAR_COLLAPSED_WIDTH : sidebarWidth.value,
  }
  window.addEventListener('pointermove', resizeSidebar)
  window.addEventListener('pointerup', stopSidebarResize, { once: true })
}

function resizeSidebar(event) {
  if (!sidebarResizeStart.value) {
    return
  }
  applySidebarWidth(sidebarResizeStart.value.width + event.clientX - sidebarResizeStart.value.x)
}

function stopSidebarResize() {
  if (!resizingSidebar.value && !sidebarResizeStart.value) {
    return
  }
  resizingSidebar.value = false
  sidebarResizeStart.value = null
  window.removeEventListener('pointermove', resizeSidebar)
  window.removeEventListener('pointerup', stopSidebarResize)
  window.localStorage.setItem('post-bubi-sidebar-width', String(sidebarWidth.value))
  window.localStorage.setItem('post-bubi-sidebar-collapsed', String(sidebarCollapsed.value))
}

function adjustSidebarWidth(offset) {
  if (!supportsSidebarResize()) {
    return
  }
  const next = sidebarCollapsed.value && offset > 0 ? 220 : sidebarWidth.value + offset
  applySidebarWidth(offset < 0 && next < 220 ? SIDEBAR_COLLAPSE_THRESHOLD : next)
  window.localStorage.setItem('post-bubi-sidebar-width', String(sidebarWidth.value))
  window.localStorage.setItem('post-bubi-sidebar-collapsed', String(sidebarCollapsed.value))
}

function applySidebarWidth(value) {
  if (value <= SIDEBAR_COLLAPSE_THRESHOLD) {
    sidebarCollapsed.value = true
    return
  }
  sidebarCollapsed.value = false
  sidebarWidth.value = clampSidebarWidth(value)
}

function handleSidebarResizeKeydown(event) {
  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    adjustSidebarWidth(-20)
  } else if (event.key === 'ArrowRight') {
    event.preventDefault()
    adjustSidebarWidth(20)
  }
}

function clampSidebarWidth(value) {
  const maximumWidth = Math.min(520, Math.max(220, window.innerWidth - 360))
  return Math.min(maximumWidth, Math.max(220, Math.round(value)))
}

function supportsSidebarResize() {
  return window.matchMedia('(min-width: 861px) and (hover: hover) and (pointer: fine)').matches
}

function toggleProtoPanel() {
  protoPanelExpanded.value = !protoPanelExpanded.value
  window.localStorage.setItem('post-bubi-proto-panel-expanded', String(protoPanelExpanded.value))
}

function toggleHeadersPanel() {
  headersExpanded.value = !headersExpanded.value
  window.localStorage.setItem('post-bubi-headers-expanded', String(headersExpanded.value))
}

function startResponseResize(event) {
  if (!supportsResponseResize()) {
    return
  }
  resizingResponse.value = true
  responseResizeStart.value = {
    y: event.clientY,
    height: responseHeight.value,
  }
  window.addEventListener('pointermove', resizeResponse)
  window.addEventListener('pointerup', stopResponseResize, { once: true })
}

function resizeResponse(event) {
  if (!responseResizeStart.value) {
    return
  }
  const offset = responseResizeStart.value.y - event.clientY
  responseHeight.value = clampResponseHeight(responseResizeStart.value.height + offset)
}

function stopResponseResize() {
  if (!resizingResponse.value && !responseResizeStart.value) {
    return
  }
  resizingResponse.value = false
  responseResizeStart.value = null
  window.removeEventListener('pointermove', resizeResponse)
  window.removeEventListener('pointerup', stopResponseResize)
  window.localStorage.setItem('post-bubi-response-height', String(responseHeight.value))
}

function adjustResponseHeight(offset) {
  if (!supportsResponseResize()) {
    return
  }
  responseHeight.value = clampResponseHeight(responseHeight.value + offset)
  window.localStorage.setItem('post-bubi-response-height', String(responseHeight.value))
}

function clampResponseHeight(value) {
  const panel = panelElement.value
  const toolbarHeight = panel?.querySelector('.toolbar')?.offsetHeight || 96
  const metaHeight = panel?.querySelector('.request-meta')?.offsetHeight || 48
  const panelHeight = panel?.clientHeight || window.innerHeight
  const minimumEditorHeight = 160
  const maximumResponseHeight = Math.max(220, panelHeight - toolbarHeight - metaHeight - minimumEditorHeight - 12)
  return Math.min(maximumResponseHeight, Math.max(220, Math.round(value)))
}

function supportsResponseResize() {
  return window.matchMedia('(hover: hover) and (pointer: fine)').matches
}

async function loadEnvironments() {
  try {
    environments.value = await apiJson('/api/environments')
    const savedId = window.localStorage.getItem('post-bubi-active-environment-id') || ''
    const currentId = String(activeEnvironmentId.value || savedId)
    const selected = environments.value.find((environment) => String(environment.id) === currentId)
    activeEnvironmentId.value = selected ? String(selected.id) : (environments.value[0] ? String(environments.value[0].id) : '')
    persistActiveEnvironment()
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

function selectActiveEnvironment() {
  persistActiveEnvironment()
  if (activeEnvironment.value) {
    workspaceStatus.value = `目前 Environment：${activeEnvironment.value.name}`
  }
}

function persistActiveEnvironment() {
  if (activeEnvironmentId.value) {
    window.localStorage.setItem('post-bubi-active-environment-id', String(activeEnvironmentId.value))
  } else {
    window.localStorage.removeItem('post-bubi-active-environment-id')
  }
}

function startCreateEnvironment() {
  environmentDraftId.value = null
  environmentDraftName.value = ''
  environmentDraftVariables.value = [newNameValueRow()]
  showEnvironmentManager.value = true
}

function openEnvironmentManager() {
  if (!activeEnvironment.value) {
    startCreateEnvironment()
    return
  }
  environmentDraftId.value = activeEnvironment.value.id
  environmentDraftName.value = activeEnvironment.value.name
  environmentDraftVariables.value = (activeEnvironment.value.variables || []).map((variable) => newNameValueRow(variable.key, variable.value))
  if (!environmentDraftVariables.value.length) {
    environmentDraftVariables.value = [newNameValueRow()]
  }
  showEnvironmentManager.value = true
}

function closeEnvironmentManager() {
  if (savingEnvironment.value || deletingEnvironment.value) {
    return
  }
  showEnvironmentManager.value = false
}

function toggleEnvironmentMenu() {
  environmentMenuOpen.value = !environmentMenuOpen.value
  if (environmentMenuOpen.value) {
    closeTreeMenu()
  }
}

function openEnvironmentCopy() {
  if (!activeEnvironment.value) {
    return
  }
  environmentMenuOpen.value = false
  environmentCopyName.value = `${activeEnvironment.value.name} 副本`
  showEnvironmentCopy.value = true
}

function closeEnvironmentCopy() {
  if (!copyingEnvironment.value) {
    showEnvironmentCopy.value = false
  }
}

async function copyEnvironment() {
  const name = environmentCopyName.value.trim()
  if (!name || !activeEnvironment.value) {
    workspaceStatus.value = 'Environment 名稱不可空白'
    return
  }
  copyingEnvironment.value = true
  try {
    const copied = await apiJson(`/api/environments/${activeEnvironment.value.id}/copy`, {
      method: 'POST',
      body: JSON.stringify({ name }),
    })
    await loadEnvironments()
    showEnvironmentCopy.value = false
    workspaceStatus.value = `Environment 已複製：${copied.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    copyingEnvironment.value = false
  }
}

function addEnvironmentVariable() {
  environmentDraftVariables.value.push(newNameValueRow())
}

function removeEnvironmentVariable(id) {
  environmentDraftVariables.value = environmentDraftVariables.value.filter((variable) => variable.id !== id)
  if (!environmentDraftVariables.value.length) {
    addEnvironmentVariable()
  }
}

async function saveEnvironment() {
  const name = environmentDraftName.value.trim()
  if (!name) {
    workspaceStatus.value = 'Environment 名稱不可空白'
    return
  }

  savingEnvironment.value = true
  try {
    const payload = {
      name,
      variables: environmentDraftVariables.value
        .map((variable) => ({ key: variable.name.trim(), value: variable.value || '' }))
        .filter((variable) => variable.key),
    }
    const saved = environmentDraftId.value
      ? await apiJson(`/api/environments/${environmentDraftId.value}`, { method: 'PUT', body: JSON.stringify(payload) })
      : await apiJson('/api/environments', { method: 'POST', body: JSON.stringify(payload) })
    await loadEnvironments()
    activeEnvironmentId.value = String(saved.id)
    persistActiveEnvironment()
    showEnvironmentManager.value = false
    workspaceStatus.value = `Environment 已儲存：${saved.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    savingEnvironment.value = false
  }
}

async function deleteEnvironment() {
  if (!environmentDraftId.value) {
    return
  }
  const confirmed = window.confirm(`確定刪除 Environment「${environmentDraftName.value}」？Request 內容不會被修改。`)
  if (!confirmed) {
    return
  }

  deletingEnvironment.value = true
  try {
    await apiJson(`/api/environments/${environmentDraftId.value}`, { method: 'DELETE' })
    if (String(activeEnvironmentId.value) === String(environmentDraftId.value)) {
      activeEnvironmentId.value = ''
    }
    await loadEnvironments()
    showEnvironmentManager.value = false
    workspaceStatus.value = 'Environment 已刪除'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    deletingEnvironment.value = false
  }
}

function formatActiveJson(options = {}) {
  if (!isJsonBodyEditor.value) {
    return
  }
  const value = activeBodyText.value.trim()
  if (!value) {
    activeBodyText.value = ''
    return
  }
  try {
    activeBodyText.value = formatJsonSource(value)
    if (!options.silent) {
      workspaceStatus.value = 'JSON 已自動排版'
    }
  } catch (error) {
    if (!options.silent) {
      workspaceStatus.value = 'JSON 格式錯誤，無法自動排版'
    }
  }
}

function syncJsonScroll(event) {
  const highlight = event.target.previousElementSibling
  if (!highlight) {
    return
  }
  highlight.scrollTop = event.target.scrollTop
  highlight.scrollLeft = event.target.scrollLeft
}

function highlightJson(value) {
  const escaped = escapeHtml(value || '')
  const highlighted = escaped.replace(
    /("(?:\\u[a-fA-F0-9]{4}|\\[^u]|[^\\"])*"(\s*:)?|-?\d+(?:\.\d+)?(?:[eE][+\-]?\d+)?\b|\btrue\b|\bfalse\b|\bnull\b)/g,
    (match) => {
      let className = 'json-number'
      if (match.endsWith(':')) {
        className = 'json-key'
      } else if (match.startsWith('"')) {
        className = 'json-string'
      } else if (match === 'true' || match === 'false') {
        className = 'json-boolean'
      } else if (match === 'null') {
        className = 'json-null'
      }
      return `<span class="${className}">${match}</span>`
    },
  )
  return highlighted || '<span class="json-placeholder">{}</span>'
}

function highlightRequestBody() {
  const body = activeBodyText.value
  if (!body) return ''
  const rules = activeJsonFieldRuleMap()
  const rendered = renderJsonSource(body, {
    escape: escapeHtml,
    key: (raw) => `<span class="json-key">${escapeHtml(raw)}</span>`,
    literal: (raw, node, pointer) => {
      const encoded = requestType.value === 'GRPC' && grpcEncodePayloadDataBase64.value && pointer === '/payload/data'
      const fieldRules = rules.get(pointer)
      if (fieldRules?.length) return renderSourceFieldRuleValue(raw, node, fieldRules, encoded)
      const content = `<span class="json-${node.type}">${escapeHtml(raw)}</span>`
      return encoded ? renderPayloadBase64JsonValue(node.value, content) : content
    },
  })
  return rendered ?? highlightJson(body)
}

function renderSourceFieldRuleValue(raw, node, rules, encoded) {
  if (node.type !== 'string' || rules[0].targetType !== 'GRPC_PAYLOAD_DATA_RANGE') {
    return renderFieldRuleSpan(`<span class="json-${node.type}">${escapeHtml(raw)}</span>`, rules[0], encoded)
  }
  let cursor = 0
  let rendered = ''
  for (const range of utf8SourceRanges(raw, rules)) {
    rendered += escapeHtml(raw.slice(cursor, range.start))
    rendered += renderFieldRuleSpan(escapeHtml(raw.slice(range.start, range.end)), range.rule, encoded)
    cursor = range.end
  }
  const content = `<span class="json-string">${rendered}${escapeHtml(raw.slice(cursor))}</span>`
  return encoded && !rendered ? renderPayloadBase64JsonValue(node.value, content) : content
}

function activeJsonFieldRuleMap() {
  const result = new Map()
  for (const rule of activeFieldRules.value) {
    const path = rule.targetType === 'GRPC_PAYLOAD_DATA_RANGE'
      ? '/payload/data'
      : rule.targetType === 'HTTP_JSON_VALUE'
        ? rule.path
        : ''
    if (path) result.set(path, [...(result.get(path) || []), rule])
  }
  return result
}

function highlightGrpcBurBasicLabel() {
  const value = String(grpcBurBasicLabel.value || '')
  const ranges = activeFieldRules.value
    .filter((rule) => rule.targetType === 'BUR_BASIC_LABEL_RANGE' && Number.isInteger(rule.start) && Number.isInteger(rule.end))
    .map((rule) => ({ rule, start: rule.start - 1, end: rule.end }))
    .sort((left, right) => left.start - right.start)

  if (!ranges.length) {
    return escapeHtml(value)
  }

  let cursor = 0
  let rendered = ''
  for (const range of ranges) {
    if (range.start >= value.length) {
      continue
    }
    const end = Math.min(range.end, value.length)
    rendered += escapeHtml(value.slice(cursor, range.start))
    rendered += `<span class="basic-label-rule-field" style="--field-rule-color:${escapeAttribute(ruleColor(range.rule.color))}" title="${escapeAttribute(fieldRuleSummary(range.rule))}">${escapeHtml(value.slice(range.start, end))}</span>`
    cursor = end
  }
  return `${rendered}${escapeHtml(value.slice(cursor))}`
}

function newFieldRule() {
  return newFieldRuleForType(requestType.value)
}

function newFieldRuleForType(type) {
  const targetType = type === 'HTTP'
    ? 'HTTP_JSON_VALUE'
    : type === 'GRPC'
      ? 'GRPC_PAYLOAD_DATA_RANGE'
      : 'BUR_BASIC_LABEL_RANGE'
  return {
    id: globalThis.crypto?.randomUUID?.() || `field-rule-${Date.now()}-${Math.random().toString(16).slice(2)}`,
    name: '未命名規則',
    enabled: true,
    color: '#AB005F',
    action: 'NONE',
    targetType,
    start: 1,
    end: 1,
    path: '',
  }
}

function addFieldRule() {
  fieldRules.value.push(newFieldRule())
}

function removeFieldRule(id) {
  fieldRules.value = fieldRules.value.filter((rule) => rule.id !== id)
}

function fieldRuleValidationMessage() {
  const targetType = requestType.value === 'HTTP'
    ? 'HTTP_JSON_VALUE'
    : requestType.value === 'GRPC'
      ? 'GRPC_PAYLOAD_DATA_RANGE'
      : 'BUR_BASIC_LABEL_RANGE'
  const enabled = activeFieldRules.value
  const names = new Set()
  const paths = new Set()
  const ranges = []
  for (const rule of enabled) {
    const name = String(rule.name || '').trim() || '未命名規則'
    if (!String(rule.name || '').trim()) return '欄位規則名稱不可空白'
    if (!/^#[0-9a-fA-F]{6}$/.test(rule.color || '')) return `欄位規則「${name}」的顏色必須為 #RRGGBB`
    if (rule.targetType !== targetType) return `欄位規則「${name}」不適用於目前 Request 類型`
    if (!['NONE', 'INCREMENT', 'TODAY_DD'].includes(rule.action)) return `欄位規則「${name}」的動作無效`
    if (!String(rule.id || '').trim() || names.has(rule.id)) return `欄位規則「${name}」的識別碼空白或重複，請刪除後重新新增`
    names.add(rule.id)
    if (targetType === 'HTTP_JSON_VALUE') {
      const path = String(rule.path || '')
      if (!path.startsWith('/') || path === '/') return `欄位規則「${name}」必須指定 HTTP JSON Pointer`
      if (/~(?:[^01]|$)/.test(path)) return `欄位規則「${name}」的 JSON Pointer 跳脫格式錯誤`
      if (paths.has(path)) return `HTTP JSON Pointer「${path}」不可設定多條啟用規則`
      paths.add(path)
      continue
    }
    const start = Number(rule.start)
    const end = Number(rule.end)
    if (!Number.isInteger(start) || !Number.isInteger(end) || start < 1 || end < start) {
      return `欄位規則「${name}」的起訖位置無效`
    }
    ranges.push({ name, start, end })
  }
  ranges.sort((left, right) => left.start - right.start)
  for (let index = 1; index < ranges.length; index += 1) {
    if (ranges[index].start <= ranges[index - 1].end) {
      return `欄位規則「${ranges[index - 1].name}」與「${ranges[index].name}」的範圍不可重疊`
    }
  }
  if (targetType === 'HTTP_JSON_VALUE' && enabled.length && bodyType.value !== 'json') {
    return 'HTTP 欄位規則只支援 JSON Body'
  }
  return ''
}

function ruleColor(value) {
  return /^#[0-9a-fA-F]{6}$/.test(value || '') ? value : '#AB005F'
}

function fieldRuleSummary(rule) {
  const action = { NONE: '標示', INCREMENT: '遞增', TODAY_DD: '今日 DD' }[rule.action] || rule.action
  const target = rule.targetType === 'HTTP_JSON_VALUE' ? rule.path || '未選擇 JSON 欄位' : `${rule.start || '?'}-${rule.end || '?'}`
  return `${rule.name || '未命名'} · ${target} · ${action}`
}

function collectHttpJsonFieldOptions(body) {
  const parsed = tryJsonParse(body)
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return []
  const result = []
  const visit = (value, path, label) => {
    if (Array.isArray(value)) return
    if (value && typeof value === 'object') {
      Object.entries(value).forEach(([key, child]) => visit(child, `${path}/${key.replaceAll('~', '~0').replaceAll('/', '~1')}`, `${label}.${key}`))
      return
    }
    result.push({ path, label })
  }
  Object.entries(parsed).forEach(([key, value]) => visit(value, `/${key.replaceAll('~', '~0').replaceAll('/', '~1')}`, key))
  return result
}

function highlightResponseBody() {
  if (errorText.value || !response.value || !rawResponseBody.value) {
    return highlightJson(responseBody.value)
  }
  const parsed = tryJsonParse(rawResponseBody.value)
  if (!parsed || typeof parsed !== 'object') {
    return highlightJson(responseBody.value)
  }
  return renderJsonValue(parsed, '$', 0, decodedResponseMap.value)
}

function renderJsonValue(value, path, depth, decodedMap) {
  const decoded = decodedMap.get(path)
  if (decoded) {
    return renderDecodedJsonValue(decoded, depth)
  }
  if (Array.isArray(value)) {
    if (!value.length) {
      return '[]'
    }
    const childDepth = depth + 1
    const rows = value.map((item, index) => {
      return `${indent(childDepth)}${renderJsonValue(item, `${path}[${index}]`, childDepth, decodedMap)}`
    })
    return `[\n${rows.join(',\n')}\n${indent(depth)}]`
  }
  if (value && typeof value === 'object') {
    const entries = Object.entries(value)
    if (!entries.length) {
      return '{}'
    }
    const childDepth = depth + 1
    const rows = entries.map(([key, item]) => {
      const keyPath = `${path}.${key}`
      return `${indent(childDepth)}<span class="json-key">${escapeHtml(JSON.stringify(key))}:</span> ${renderJsonValue(item, keyPath, childDepth, decodedMap)}`
    })
    return `{\n${rows.join(',\n')}\n${indent(depth)}}`
  }
  return renderJsonPrimitive(value)
}

function renderFieldRuleSpan(content, rule, base64Encoded) {
  const action = { NONE: '標示', INCREMENT: '+1', TODAY_DD: 'DD' }[rule.action] || rule.action
  const badge = base64Encoded ? `${action} · BASE64` : action
  return `<span class="json-field-rule" style="--field-rule-color:${escapeAttribute(ruleColor(rule.color))}" title="${escapeAttribute(fieldRuleSummary(rule))}">${content}<span class="json-field-rule-badge">${escapeHtml(badge)}</span></span>`
}

function renderDecodedJsonValue(decoded, depth) {
  const parsed = tryJsonParse(decoded.decoded)
  const rendered = parsed && typeof parsed === 'object'
    ? renderJsonValue(parsed, decoded.matchPath, depth, new Map())
    : renderJsonPrimitive(decoded.decoded)
  return `<span class="json-decoded-field" title="原始 base64: ${escapeAttribute(decoded.original || '')}">${rendered}</span><span class="json-decoded-badge">decoded</span>`
}

function renderPayloadBase64JsonValue(value, content = renderJsonPrimitive(value)) {
  return `<span class="json-base64-send-field" title="送出時會將此值以 UTF-8 編碼為 Base64">${content}<span class="json-base64-send-badge">BASE64</span></span>`
}

function renderJsonPrimitive(value) {
  if (value === null) {
    return '<span class="json-null">null</span>'
  }
  if (typeof value === 'string') {
    return `<span class="json-string">${escapeHtml(JSON.stringify(value))}</span>`
  }
  if (typeof value === 'number') {
    return `<span class="json-number">${escapeHtml(String(value))}</span>`
  }
  if (typeof value === 'boolean') {
    return `<span class="json-boolean">${value}</span>`
  }
  return `<span class="json-string">${escapeHtml(JSON.stringify(String(value)))}</span>`
}

function indent(depth) {
  return '  '.repeat(depth)
}

function escapeHtml(value) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
}

function escapeAttribute(value) {
  return escapeHtml(value).replaceAll('"', '&quot;')
}

function warnBeforeUnload(event) {
  if (!hasUnsavedChanges.value && !textFormatManager.value?.dirty) {
    return
  }
  event.preventDefault()
  event.returnValue = ''
}

function confirmDiscardUnsavedChanges() {
  if (saving.value || preparingRequest.value || batchStarting.value) {
    workspaceStatus.value = 'Request 準備或儲存中，請稍候再切換'
    return false
  }
  if (!hasUnsavedChanges.value) {
    return true
  }
  return window.confirm('目前 Request 有未儲存變更，切換後會遺失。是否繼續？')
}

function snapshotEditorState() {
  return JSON.stringify({
    selectedRequestId: selectedRequestId.value,
    selectedCollectionId: selectedCollectionId.value,
    selectedFolderId: selectedFolderId.value,
    requestName: requestName.value,
    payload: editorPayload(),
  })
}

function markEditorSaved() {
  savedEditorState.value = snapshotEditorState()
}

async function loadCollections() {
  loadingCollections.value = true
  const wasDirty = hasUnsavedChanges.value
  let autoSelectedCollection = false
  try {
    collections.value = await apiJson('/api/collections')
    synchronizeCollapsedCollections()
    if (!selectedCollectionId.value && collections.value.length) {
      selectedCollectionId.value = collections.value[0].id
      autoSelectedCollection = true
    }
    if (selectedFolderId.value && !folderExists(selectedFolderId.value)) {
      selectedFolderId.value = null
    }
    workspaceStatus.value = collections.value.length ? 'Collection 已載入' : '請先新增 Collection'
    if (autoSelectedCollection && !wasDirty) {
      markEditorSaved()
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    loadingCollections.value = false
  }
}

async function createCollection() {
  const name = window.prompt('Collection 名稱', '預設 Collection')
  if (!name || !name.trim()) {
    return
  }

  try {
    const collection = await apiJson('/api/collections', {
      method: 'POST',
      body: JSON.stringify({ name: name.trim(), description: '' }),
    })
    selectedCollectionId.value = collection.id
    selectedFolderId.value = null
    selectedRequestId.value = null
    await loadCollections()
    workspaceStatus.value = 'Collection 已新增'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

function openCollectionRename(collection) {
  closeTreeMenu()
  collectionRenameDraft.value = collection
  collectionRenameValue.value = collection.name
  showCollectionRename.value = true
}

function closeCollectionRename() {
  showCollectionRename.value = false
  collectionRenameDraft.value = null
  collectionRenameValue.value = ''
}

async function saveCollectionRename() {
  const collection = collectionRenameDraft.value
  const name = collectionRenameValue.value.trim()
  if (!collection || !name) {
    workspaceStatus.value = 'Collection 名稱不可空白'
    return
  }

  savingCollectionRename.value = true
  try {
    await updateCollection(collection, { name })
    await loadCollections()
    workspaceStatus.value = `Collection 已改名：${name}`
    closeCollectionRename()
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    savingCollectionRename.value = false
  }
}

async function createFolder(collectionId, parentFolderId) {
  const name = window.prompt('Folder 名稱', parentFolderId ? '子資料夾' : '新資料夾')
  if (!name || !name.trim()) {
    return
  }

  try {
    const folder = await apiJson('/api/folders', {
      method: 'POST',
      body: JSON.stringify({
        collectionId,
        parentFolderId,
        name: name.trim(),
        sortOrder: nextFolderSortOrder(collectionId),
      }),
    })
    selectedCollectionId.value = collectionId
    selectedFolderId.value = folder.id
    selectedRequestId.value = null
    await loadCollections()
    workspaceStatus.value = 'Folder 已新增'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

function treeMenuId(kind, id) {
  return `${kind}:${id}`
}

function toggleTreeMenu(menuId) {
  openTreeMenu.value = openTreeMenu.value === menuId ? '' : menuId
}

function isCollectionCollapsed(collectionId) {
  return !collectionSearch.value.trim() && collapsedCollectionIds.value.has(collectionId)
}

function handleWorkspaceKeydown(event) {
  if (event.key !== 'Escape' || document.querySelector('[role="dialog"]')) return
  mobileNavigationOpen.value = false
  closeTreeMenu()
  environmentMenuOpen.value = false
}

async function copyResponseBody() {
  try {
    await copyText(responseBody.value)
    workspaceStatus.value = 'Response Body 已複製'
  } catch {
    workspaceStatus.value = '無法存取剪貼簿，請選取 Response Body 複製'
  }
}

function requestTreeIcon(type) {
  if (type === 'HTTP') {
    return Globe
  }
  if (type === 'GRPC') {
    return RadioTower
  }
  if (type === 'GRPC_BUR') {
    return Binary
  }
  return FileText
}

function toggleCollectionCollapsed(collectionId) {
  const collapsed = new Set(collapsedCollectionIds.value)
  if (collapsed.has(collectionId)) {
    collapsed.delete(collectionId)
  } else {
    collapsed.add(collectionId)
  }
  collapsedCollectionIds.value = collapsed
  persistCollapsedCollections()
}

function synchronizeCollapsedCollections() {
  const activeCollectionIds = new Set(collections.value.map((collection) => collection.id))
  const collapsed = new Set([...collapsedCollectionIds.value].filter((id) => activeCollectionIds.has(id)))
  if (collapsed.size !== collapsedCollectionIds.value.size) {
    collapsedCollectionIds.value = collapsed
    persistCollapsedCollections()
  }
}

function persistCollapsedCollections() {
  window.localStorage.setItem('post-bubi-collapsed-collections', JSON.stringify([...collapsedCollectionIds.value]))
}

function closeTreeMenu() {
  openTreeMenu.value = ''
}

function closeTreeMenuOnOutsideClick(event) {
  if (!openTreeMenu.value && !environmentMenuOpen.value) {
    return
  }
  const target = event.target
  if (target instanceof Element && target.closest('.tree-action-menu, .environment-menu-wrapper')) {
    return
  }
  closeTreeMenu()
  environmentMenuOpen.value = false
}

function prepareNewRequest(collectionId, folderId) {
  closeTreeMenu()
  if (!confirmDiscardUnsavedChanges()) {
    return
  }
  cacheCurrentResponse()
  selectedCollectionId.value = collectionId
  selectedFolderId.value = folderId || null
  newDraftRequest({ force: true })
  activeRequestTab.value = 'params'
  workspaceStatus.value = '已建立新 Request 草稿'
}

async function createFolderFromMenu(collectionId, parentFolderId) {
  closeTreeMenu()
  await createFolder(collectionId, parentFolderId)
}

async function deleteCollectionFromMenu(collection) {
  closeTreeMenu()
  await deleteCollection(collection)
}

async function deleteFolderFromMenu(collection, folder) {
  closeTreeMenu()
  await deleteFolder(collection, folder)
}

async function loadProtos() {
  try {
    protos.value = await apiJson('/api/protos')
    if (!protoPanelPreferenceLoaded) {
      const savedExpanded = window.localStorage.getItem('post-bubi-proto-panel-expanded')
      protoPanelExpanded.value = savedExpanded == null ? !protos.value.length : savedExpanded === 'true'
      protoPanelPreferenceLoaded = true
    }
    if (!protos.value.length) {
      protoPanelExpanded.value = true
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function uploadProto(event) {
  const file = event.target.files?.[0]
  if (!file) {
    return
  }

  try {
    const formData = new FormData()
    formData.append('file', file)
    const response = await fetch('/api/protos', {
      method: 'POST',
      body: formData,
    })
    const payload = await response.json()
    if (!response.ok) {
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    await loadProtos()
    protoPanelExpanded.value = true
    window.localStorage.setItem('post-bubi-proto-panel-expanded', 'true')
    const uploaded = protos.value.find((proto) => proto.protoId === payload.protoId)
    if (uploaded) {
      await inspectProto(uploaded)
    }
    workspaceStatus.value = `Proto 已上傳：${payload.originalFilename}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    event.target.value = ''
  }
}

async function inspectProto(proto) {
  selectedProto.value = proto
  try {
    selectedProtoInspect.value = await apiJson(`/api/protos/${proto.protoId}/inspect`)
    workspaceStatus.value = 'Proto inspect 已載入'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

function applyProtoMethod(service, methodDefinition) {
  if (!confirmDiscardUnsavedChanges()) {
    return
  }
  const serviceName = fullProtoServiceName(service.name)
  requestType.value = 'GRPC'
  grpcServiceName.value = serviceName
  grpcMethodName.value = methodDefinition.name
  grpcProtoId.value = selectedProto.value?.protoId || ''
  grpcBodyText.value = '{}'
  requestName.value = `${serviceName}/${methodDefinition.name}`
  activeRequestTab.value = 'body'
  response.value = null
  errorText.value = ''
  cancellationText.value = ''
  workspaceStatus.value = '已套用 Proto method 到 gRPC request'
}

function fullProtoServiceName(serviceName) {
  const packageName = selectedProtoInspect.value?.packageName || ''
  if (!packageName || serviceName.includes('.')) {
    return serviceName
  }
  return `${packageName}.${serviceName}`
}

async function exportWorkspace() {
  try {
    const response = await fetch('/api/workspace/export')
    if (!response.ok) {
      const payload = await response.json()
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    const blob = await response.blob()
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = 'post-bubi-workspace.zip'
    link.click()
    URL.revokeObjectURL(url)
    workspaceStatus.value = 'Workspace 已匯出'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function exportCollection(collection) {
  closeTreeMenu()
  try {
    const response = await fetch(`/api/collections/${collection.id}/export`)
    if (!response.ok) {
      const payload = await response.json()
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    downloadZip(await response.blob(), `post-bubi-${safeDownloadName(collection.name)}.zip`)
    workspaceStatus.value = `Collection 已匯出：${collection.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function exportRequest(request) {
  closeTreeMenu()
  try {
    const response = await fetch(`/api/requests/${request.id}/export`)
    if (!response.ok) {
      const payload = await response.json()
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    downloadZip(await response.blob(), `post-bubi-request-${safeDownloadName(request.name)}.zip`)
    workspaceStatus.value = `Request 已匯出：${request.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function exportEnvironment() {
  if (!activeEnvironment.value) {
    return
  }
  environmentMenuOpen.value = false
  const confirmed = window.confirm(`Environment「${activeEnvironment.value.name}」的匯出檔會包含全部變數值，可能含有 Token、帳密或內網位址。確定匯出？`)
  if (!confirmed) {
    return
  }
  try {
    const response = await fetch(`/api/environments/${activeEnvironment.value.id}/export`)
    if (!response.ok) {
      const payload = await response.json()
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    downloadZip(await response.blob(), `post-bubi-environment-${safeDownloadName(activeEnvironment.value.name)}.zip`)
    workspaceStatus.value = `Environment 已匯出：${activeEnvironment.value.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function importEnvironment(event) {
  const file = event.target.files?.[0]
  if (!file) {
    return
  }
  environmentMenuOpen.value = false
  try {
    const formData = new FormData()
    formData.append('file', file)
    const response = await fetch('/api/environments/import', { method: 'POST', body: formData })
    const payload = await response.json()
    if (!response.ok) {
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    await loadEnvironments()
    workspaceStatus.value = `Environment 已匯入：${payload.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    event.target.value = ''
  }
}

function downloadZip(blob, filename) {
  downloadBlob(blob, filename)
}

function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}

function safeDownloadName(value) {
  return String(value || 'archive').trim().replace(/[^A-Za-z0-9._-]+/g, '-') || 'archive'
}

async function importWorkspace(event) {
  const file = event.target.files?.[0]
  if (!file) {
    return
  }
  if (!confirmDiscardUnsavedChanges()) {
    event.target.value = ''
    return
  }

  try {
    const formData = new FormData()
    formData.append('file', file)
    const response = await fetch('/api/workspace/import', {
      method: 'POST',
      body: formData,
    })
    const payload = await response.json()
    if (!response.ok) {
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    selectedCollectionId.value = null
    selectedRequestId.value = null
    await loadCollections()
    newDraftRequest({ force: true })
    await loadProtos()
    await loadEnvironments()
    workspaceStatus.value = `匯入完成：${payload.collections} 個 Collection、${payload.requests} 個 Request、${payload.protos || 0} 個 Proto、${payload.environments || 0} 個 Environment`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    event.target.value = ''
  }
}

async function importRequestToTarget(event, targetCollectionId, targetFolderId) {
  const file = event.target.files?.[0]
  if (!file) {
    return
  }
  closeTreeMenu()
  if (!confirmDiscardUnsavedChanges()) {
    event.target.value = ''
    return
  }
  cacheCurrentResponse()
  newDraftRequest({ force: true })

  try {
    const formData = new FormData()
    formData.append('file', file)
    const query = new URLSearchParams({ targetCollectionId: String(targetCollectionId) })
    if (targetFolderId) {
      query.set('targetFolderId', String(targetFolderId))
    }
    const response = await fetch(`/api/workspace/import?${query}`, {
      method: 'POST',
      body: formData,
    })
    const payload = await response.json()
    if (!response.ok) {
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    await loadCollections()
    await loadProtos()
    const importedRequest = findRequestById(payload.importedRequestId)
    if (importedRequest) {
      await selectRequest(importedRequest)
    }
    workspaceStatus.value = `Request 已匯入：${importedRequest?.name || '已加入指定位置'}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    event.target.value = ''
  }
}

function findRequestById(requestId) {
  if (!requestId) {
    return null
  }
  for (const collection of collections.value) {
    const request = (collection.requests || []).find((item) => item.id === requestId)
    if (request) {
      return request
    }
  }
  return null
}

async function deleteCollection(collection) {
  const folderCount = collection.folders?.length || 0
  const requestCount = collection.requests?.length || 0
  const confirmed = window.confirm(`確定刪除 Collection「${collection.name}」？底下 ${folderCount} 個 Folder 與 ${requestCount} 個 Request 會一起刪除。`)
  if (!confirmed) {
    return
  }

  deletingCollection.value = true
  try {
    await apiJson(`/api/collections/${collection.id}`, { method: 'DELETE' })
    clearCachedResponses(collection.requests || [])
    if (selectedCollectionId.value === collection.id) {
      selectedCollectionId.value = null
      selectedFolderId.value = null
      selectedRequestId.value = null
      newDraftRequest({ force: true })
    }
    await loadCollections()
    if (!collections.value.length) {
      selectedCollectionId.value = null
      workspaceStatus.value = 'Collection 已刪除，請新增 Collection'
    } else {
      selectedCollectionId.value = collections.value[0].id
      selectedFolderId.value = null
      workspaceStatus.value = 'Collection 已刪除'
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    deletingCollection.value = false
  }
}

async function duplicateRequest(request) {
  try {
    const duplicated = await apiJson(`/api/requests/${request.id}/duplicate`, { method: 'POST' })
    await loadCollections()
    workspaceStatus.value = `Request 已複製：${duplicated.name}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function duplicateRequestFromMenu(request) {
  closeTreeMenu()
  await duplicateRequest(request)
}

async function deleteRequestFromMenu(request) {
  closeTreeMenu()
  const confirmed = window.confirm(`確定刪除 Request「${request.name}」？`)
  if (!confirmed) {
    return
  }

  deleting.value = true
  try {
    await apiJson(`/api/requests/${request.id}`, { method: 'DELETE' })
    responseCacheByRequestId.delete(request.id)
    if (selectedRequestId.value === request.id) {
      selectedRequestId.value = null
      newDraftRequest({ force: true })
    }
    await loadCollections()
    workspaceStatus.value = 'Request 已刪除'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    deleting.value = false
  }
}

function startTreeDrag(kind, item, collection, event) {
  draggingTreeItem.value = {
    kind,
    id: item.id,
    collectionId: collection.id,
    parentId: kind === 'folder' ? item.parentFolderId || null : kind === 'request' ? item.folderId || null : null,
  }
  event.dataTransfer?.setData('text/plain', `${kind}:${item.id}`)
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = kind === 'request' ? 'move' : 'move'
  }
}

function endTreeDrag() {
  draggingTreeItem.value = null
  treeDropTarget.value = ''
}

function treeRowClasses(kind, id) {
  return {
    'is-dragging': draggingTreeItem.value?.kind === kind && draggingTreeItem.value?.id === id,
    'is-drop-target': treeDropTarget.value === treeDropTargetId(kind, id),
  }
}

function treeDropTargetId(kind, id) {
  return `${kind}:${id}`
}

function markTreeDropTarget(kind, id) {
  if (draggingTreeItem.value) {
    treeDropTarget.value = treeDropTargetId(kind, id)
  }
}

function clearTreeDropTarget(kind, id) {
  if (treeDropTarget.value === treeDropTargetId(kind, id)) {
    treeDropTarget.value = ''
  }
}

function consumeTreeDrag() {
  const dragged = draggingTreeItem.value
  draggingTreeItem.value = null
  treeDropTarget.value = ''
  return dragged
}

async function dropOnCollection(collection) {
  const dragged = consumeTreeDrag()
  if (!dragged || (dragged.kind === 'collection' && dragged.id === collection.id)) {
    return
  }

  try {
    if (dragged.kind === 'collection') {
      const ordered = reorderItems(collections.value, dragged.id, collection.id)
      await Promise.all(ordered.map((item, index) => updateCollection(item, { sortOrder: index + 1 })))
      await loadCollections()
      workspaceStatus.value = 'Collection 排序已更新'
      return
    }
    if (dragged.kind === 'request') {
      await moveRequestToContainer(dragged, collection, null)
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function dropOnFolder(folder, collection) {
  const dragged = consumeTreeDrag()
  if (!dragged || (dragged.kind === 'folder' && dragged.id === folder.id)) {
    return
  }

  try {
    if (dragged.kind === 'folder') {
      const targetParentId = folder.parentFolderId || null
      if (dragged.collectionId !== collection.id || dragged.parentId !== targetParentId) {
        workspaceStatus.value = 'Folder 目前僅支援同層排序'
        return
      }
      const siblings = (collection.folders || [])
        .filter((folder) => (folder.parentFolderId || null) === targetParentId)
        .sort(compareBySortOrder)
      const ordered = reorderItems(siblings, dragged.id, folder.id)
      await Promise.all(ordered.map((folder, index) => updateFolderSortOrder(folder, index + 1)))
      await loadCollections()
      workspaceStatus.value = 'Folder 排序已更新'
      return
    }
    if (dragged.kind === 'request') {
      await moveRequestToContainer(dragged, collection, folder.id)
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function dropOnRequest(target, collection) {
  const dragged = consumeTreeDrag()
  if (!dragged || dragged.kind !== 'request' || dragged.id === target.id) {
    return
  }

  try {
    await moveRequestBefore(dragged, target, collection)
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function moveRequestToContainer(dragged, targetCollection, targetFolderId) {
  const sourceCollection = collections.value.find((collection) => collection.id === dragged.collectionId)
  const request = findRequestInCollections(dragged.id)
  if (!sourceCollection || !request) {
    return
  }

  const sameContainer = sourceCollection.id === targetCollection.id && (dragged.parentId || null) === (targetFolderId || null)
  const sourceSiblings = requestsInFolder(sourceCollection, dragged.parentId).filter((item) => item.id !== request.id)
  if (sameContainer) {
    await updateRequestPositions([...sourceSiblings, request], sourceCollection.id, targetFolderId)
  } else {
    const targetSiblings = requestsInFolder(targetCollection, targetFolderId).filter((item) => item.id !== request.id)
    await updateRequestPositions(sourceSiblings, sourceCollection.id, dragged.parentId)
    await updateRequestPositions([...targetSiblings, request], targetCollection.id, targetFolderId)
  }
  await loadCollections()
  workspaceStatus.value = `Request 已移至 ${targetCollection.name}${targetFolderId ? ' 的 Folder' : ''}`
}

async function moveRequestBefore(dragged, target, targetCollection) {
  const sourceCollection = collections.value.find((collection) => collection.id === dragged.collectionId)
  const request = findRequestInCollections(dragged.id)
  const targetFolderId = target.folderId || null
  if (!sourceCollection || !request) {
    return
  }

  const sameContainer = sourceCollection.id === targetCollection.id && (dragged.parentId || null) === targetFolderId
  if (sameContainer) {
    const ordered = reorderItems(requestsInFolder(sourceCollection, targetFolderId), request.id, target.id)
    await updateRequestPositions(ordered, sourceCollection.id, targetFolderId)
  } else {
    const sourceSiblings = requestsInFolder(sourceCollection, dragged.parentId).filter((item) => item.id !== request.id)
    const targetSiblings = requestsInFolder(targetCollection, targetFolderId).filter((item) => item.id !== request.id)
    const targetIndex = targetSiblings.findIndex((item) => item.id === target.id)
    targetSiblings.splice(Math.max(0, targetIndex), 0, request)
    await updateRequestPositions(sourceSiblings, sourceCollection.id, dragged.parentId)
    await updateRequestPositions(targetSiblings, targetCollection.id, targetFolderId)
  }
  await loadCollections()
  workspaceStatus.value = `Request 已移至 ${targetCollection.name}`
}

function findRequestInCollections(requestId) {
  return collections.value
    .flatMap((collection) => collection.requests || [])
    .find((request) => request.id === requestId)
}

async function updateRequestPositions(requests, collectionId, folderId) {
  await Promise.all(requests.map((request, index) => updateRequestPosition(request, collectionId, folderId, index + 1)))
}

function reorderItems(items, draggedId, targetId) {
  const ordered = [...items]
  const draggedIndex = ordered.findIndex((item) => item.id === draggedId)
  const targetIndex = ordered.findIndex((item) => item.id === targetId)
  if (draggedIndex < 0 || targetIndex < 0) {
    return ordered
  }
  const [dragged] = ordered.splice(draggedIndex, 1)
  ordered.splice(targetIndex, 0, dragged)
  return ordered
}

function updateFolderSortOrder(folder, sortOrder) {
  return apiJson(`/api/folders/${folder.id}`, {
    method: 'PUT',
    body: JSON.stringify({
      parentFolderId: folder.parentFolderId || null,
      name: folder.name,
      sortOrder,
    }),
  })
}

function updateRequestPosition(request, collectionId, folderId, sortOrder) {
  return apiJson(`/api/requests/${request.id}`, {
    method: 'PUT',
    body: JSON.stringify({
      collectionId,
      folderId,
      type: request.type,
      name: request.name,
      sortOrder,
      payloadJson: request.payloadJson,
    }),
  })
}

function updateCollection(collection, changes = {}) {
  return apiJson(`/api/collections/${collection.id}`, {
    method: 'PUT',
    body: JSON.stringify({
      name: changes.name || collection.name,
      description: collection.description || '',
      sortOrder: changes.sortOrder ?? collection.sortOrder,
    }),
  })
}

function selectCollection(collectionId) {
  if (selectedCollectionId.value === collectionId && !selectedFolderId.value && !selectedRequestId.value) {
    return
  }
  if (!confirmDiscardUnsavedChanges()) {
    return
  }
  cacheCurrentResponse()
  selectedCollectionId.value = collectionId
  selectedFolderId.value = null
  selectedRequestId.value = null
  newDraftRequest({ force: true })
  workspaceStatus.value = '已選擇 Collection'
}

function selectFolder(folder) {
  if (selectedFolderId.value === folder.id && !selectedRequestId.value) {
    return
  }
  if (!confirmDiscardUnsavedChanges()) {
    return
  }
  cacheCurrentResponse()
  selectedCollectionId.value = folder.collectionId
  selectedFolderId.value = folder.id
  selectedRequestId.value = null
  newDraftRequest({ force: true })
  workspaceStatus.value = '已選擇 Folder'
}

async function deleteFolder(collection, folder) {
  const requestCount = requestsInFolder(collection, folder.id).length
  const confirmed = window.confirm(`確定刪除 Folder「${folder.name}」？底下 ${requestCount} 個 Request 會一起刪除。若有子 Folder，請先刪除子 Folder。`)
  if (!confirmed) {
    return
  }

  deletingFolder.value = true
  try {
    await apiJson(`/api/folders/${folder.id}`, { method: 'DELETE' })
    clearCachedResponses(requestsInFolder(collection, folder.id))
    if (selectedFolderId.value === folder.id) {
      selectedFolderId.value = null
      selectedRequestId.value = null
      newDraftRequest({ force: true })
    }
    await loadCollections()
    workspaceStatus.value = 'Folder 已刪除'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    deletingFolder.value = false
  }
}

async function selectRequest(request) {
  if (selectedRequestId.value === request.id) {
    return
  }
  if (!confirmDiscardUnsavedChanges()) {
    return
  }
  const wasDisplayingBatch = activeResponseTab.value === 'batch'
  cacheCurrentResponse()
  clearBatchRunHistory()
  selectedCollectionId.value = request.collectionId
  selectedFolderId.value = request.folderId || null
  selectedRequestId.value = request.id
  requestName.value = request.name
  const payload = safeJsonParse(request.payloadJson)
  payload.requestType = payload.requestType || request.type || 'HTTP'
  loadPayloadToEditor(payload)
  const restoredResponse = restoreCachedResponse(request.id)
  markEditorSaved()
  if (wasDisplayingBatch) {
    if (supportsBatch()) {
      activeResponseTab.value = 'batch'
      await loadBatchRunHistory()
    } else {
      activeResponseTab.value = 'body'
    }
  }
  workspaceStatus.value = restoredResponse ? '已載入 Request（已還原暫存 Response）' : '已載入 Request'
}

function newDraftRequest(options = {}) {
  if (options?.force !== true && !confirmDiscardUnsavedChanges()) {
    return
  }
  clearBatchRunHistory()
  selectedRequestId.value = null
  requestName.value = defaultRequestName()
  method.value = 'GET'
  url.value = 'http://localhost:18080/api/health'
  paramsText.value = ''
  headersText.value = 'Accept=application/json'
  headerRows.value = [newNameValueRow('Accept', 'application/json')]
  restoreCookieEditor()
  restoreFixedWidthEditor()
  bodyType.value = 'none'
  bodyText.value = '{\n  "name": "Post Bubi"\n}'
  formDataParts.value = [newFormDataPart()]
  responseDecodeRows.value = [newNameValueRow()]
  fieldRules.value = []
  timeoutMillis.value = 30000
  followRedirects.value = true
  ignoreSslVerification.value = true
  grpcBurPreview.value = null
  response.value = null
  errorText.value = ''
  cancellationText.value = ''
  markEditorSaved()
}

function defaultRequestName() {
  if (requestType.value === 'GRPC_BUR') {
    return '未命名 gRPC BUR Request'
  }
  return requestType.value === 'GRPC' ? '未命名 gRPC Request' : '未命名 HTTP Request'
}

async function saveRequest() {
  if (saving.value) return false
  if (!selectedCollectionId.value) {
    workspaceStatus.value = '請先新增或選擇 Collection'
    return false
  }
  if (!requestName.value.trim()) {
    workspaceStatus.value = 'Request 名稱不可空白'
    return false
  }
  const validationError = fieldRuleValidationMessage() || cookieValidationMessage()
  if (validationError) {
    workspaceStatus.value = validationError
    return false
  }

  saving.value = true
  try {
    const savedState = JSON.parse(snapshotEditorState())
    const payloadJson = JSON.stringify(editorPayload())
    if (selectedRequestId.value) {
      await apiJson(`/api/requests/${selectedRequestId.value}`, {
        method: 'PUT',
        body: JSON.stringify({
          folderId: selectedFolderId.value,
          type: requestType.value,
          name: requestName.value.trim(),
          sortOrder: collections.value.flatMap((collection) => collection.requests || [])
            .find((request) => request.id === selectedRequestId.value)?.sortOrder ?? 0,
          payloadJson,
        }),
      })
      workspaceStatus.value = 'Request 已儲存'
    } else {
      const created = await apiJson('/api/requests', {
        method: 'POST',
        body: JSON.stringify({
          collectionId: selectedCollectionId.value,
          folderId: selectedFolderId.value,
          type: requestType.value,
          name: requestName.value.trim(),
          sortOrder: 0,
          payloadJson,
        }),
      })
      selectedRequestId.value = created.id
      savedState.selectedRequestId = created.id
      cacheCurrentResponse(created.id)
      workspaceStatus.value = 'Request 已新增'
    }
    savedEditorState.value = JSON.stringify(savedState)
    await loadCollections()
    return true
  } catch (error) {
    workspaceStatus.value = readableError(error)
    return false
  } finally {
    saving.value = false
  }
}

async function deleteSelectedRequest() {
  if (!selectedRequestId.value) {
    return
  }
  const confirmed = window.confirm(`確定刪除 Request「${requestName.value}」？`)
  if (!confirmed) {
    return
  }

  deleting.value = true
  try {
    await apiJson(`/api/requests/${selectedRequestId.value}`, { method: 'DELETE' })
    responseCacheByRequestId.delete(selectedRequestId.value)
    selectedRequestId.value = null
    newDraftRequest({ force: true })
    await loadCollections()
    workspaceStatus.value = 'Request 已刪除'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    deleting.value = false
  }
}

async function sendCurrentRequest() {
  if (saving.value || sending.value || preparingRequest.value || batchStarting.value) return
  activeResponseTab.value = 'body'
  errorText.value = ''
  cancellationText.value = ''
  preparingRequest.value = true
  try {
    if (!selectedCollectionId.value || !requestName.value.trim() || fieldRuleValidationMessage() || cookieValidationMessage()) {
      await saveRequest()
      throw new Error(`Request 未儲存，無法送出：${workspaceStatus.value}`)
    }
    const prepared = await prepareCurrentFieldRules()
    applyPreparedFieldRules(prepared)
    await nextTick()
    if (!await saveRequest()) throw new Error(`Request 未儲存，無法送出：${workspaceStatus.value}`)
    if (hasUnsavedChanges.value) throw new Error('儲存期間 Request 內容已變更，請再次按送出以儲存最新內容。')
    if (prepared.environmentState !== undefined && prepared.environmentState !== executionEnvironmentState()) throw new Error('儲存期間 Environment 已變更，請重新送出。')
    preparingRequest.value = false
    if (requestType.value === 'GRPC_BUR') await sendGrpcBurRequest(prepared.executionPayload)
    else if (requestType.value === 'GRPC') await sendGrpcRequest(prepared.executionPayload)
    else await sendHttpRequest(prepared.executionPayload)
  } catch (error) {
    errorText.value = readableError(error)
  } finally {
    preparingRequest.value = false
  }
}

async function prepareCurrentFieldRules(increment = 1, useRules = true) {
  const state = snapshotEditorState()
  const environmentState = executionEnvironmentState()
  const type = requestType.value
  const payload = batchExecutePayloadForRules(useRules)
  const prepared = await prepareFieldRuleDispatch({ type, payload,
    sourceFixedWidth: type === 'GRPC' ? grpcFixedWidth.value : undefined,
    sourceBody: type === 'GRPC' ? grpcBodyText.value : bodyText.value, increment,
    prepare: (path, request) => apiJson(path, { method: 'POST', body: JSON.stringify(request) }) })
  if (snapshotEditorState() !== state || executionEnvironmentState() !== environmentState) {
    throw new Error('準備期間 Request 或 Environment 已變更，請重新送出。')
  }
  return { ...prepared, environmentState }
}

function executionEnvironmentState() {
  return JSON.stringify({ id: activeEnvironmentId.value, environment: activeEnvironment.value })
}

function applyPreparedFieldRules(prepared) {
  if (!prepared.changed) return
  if (requestType.value === 'GRPC_BUR') {
    grpcBurBasicLabel.value = prepared.basicLabel
    grpcBurPreview.value = prepared.preview
  } else if (requestType.value === 'GRPC' && prepared.fixedWidth) grpcFixedWidth.value = prepared.fixedWidth
  else if (requestType.value === 'GRPC') grpcBodyText.value = prepared.body
  else bodyText.value = prepared.body
}

function openBatchRunner() {
  if (!supportsBatch()) {
    return
  }
  batchStartError.value = ''
  batchUseFieldRules.value = true
  showBatchRunner.value = true
}

function trackModalBackdropPointerDown(event) {
  modalBackdropPointerDown = event.target === event.currentTarget
}

function dismissModalOnBackdropPointerUp(event, closeModal) {
  const startedOnBackdrop = modalBackdropPointerDown
  modalBackdropPointerDown = false
  if (startedOnBackdrop && event.target === event.currentTarget) {
    closeModal()
  }
}

function openCurlDialog() {
  if (requestType.value !== 'HTTP') {
    return
  }
  curlShell.value = 'bash'
  curlResolveVariables.value = false
  showCurlDialog.value = true
}

function closeCurlDialog() {
  showCurlDialog.value = false
}

async function copyCurlCommand() {
  const command = curlPreview.value.command
  if (!command) {
    return
  }

  try {
    await copyText(command)
    workspaceStatus.value = 'cURL 指令已複製到剪貼簿'
  } catch (error) {
    workspaceStatus.value = `cURL 複製失敗：${readableError(error)}`
  }
}

function handleRequestTypeChange() {
  if (!supportsBatch() && activeResponseTab.value === 'batch') {
    activeResponseTab.value = 'body'
  }
}

async function selectResponseTab(tabKey) {
  activeResponseTab.value = tabKey
  if (tabKey === 'batch') {
    await loadBatchRunHistory()
  }
}

function closeBatchRunner() {
  if (batchStarting.value) {
    return
  }
  showBatchRunner.value = false
  batchStartError.value = ''
}

async function startBatchRun() {
  if (batchStarting.value || preparingRequest.value || saving.value || sending.value) return
  const fieldRuleError = batchUseFieldRules.value ? fieldRuleValidationMessage() : ''
  if (fieldRuleError) {
    batchStartError.value = fieldRuleError
    return
  }
  batchStarting.value = true
  batchStartError.value = ''
  const savedRequestId = selectedRequestId.value
  try {
    validateBatchConfiguration()
    const config = {
      mode: batchMode.value, totalCount: Number(batchTotalCount.value),
      maxConcurrency: batchMode.value === 'RESPONSE_INTERVAL' ? null : batchMaxConcurrency.value,
      intervalMillis: batchMode.value === 'RESPONSE_INTERVAL' ? batchIntervalMillis.value : null,
      deadlineMillis: batchMode.value === 'DEADLINE' ? batchDeadlineMillis.value : null,
    }
    const prepared = await prepareCurrentFieldRules(config.totalCount, batchUseFieldRules.value)
    applyPreparedFieldRules(prepared)
    await nextTick()
    if (prepared.changed && savedRequestId) {
      if (!await saveRequest()) throw new Error(`Request 未儲存，無法開始批次：${workspaceStatus.value}`)
      if (hasUnsavedChanges.value) throw new Error('儲存期間 Request 已變更，請重新開始批次。')
    }
    if (prepared.environmentState !== undefined && prepared.environmentState !== executionEnvironmentState()) throw new Error('準備期間 Environment 已變更，請重新開始批次。')
    const payload = prepared.payload
    const started = await apiJson(batchApiBase(), {
      method: 'POST',
      body: JSON.stringify({
        requestId: savedRequestId,
        ...batchRequestProperty(payload),
        ...config,
      }),
    })
    batchRun.value = started
    batchItems.value = []
    batchItemsPage.value = 0
    batchItemsTotal.value = 0
    selectedBatchItemId.value = null
    batchRunHistoryPage.value = 0
    if (savedRequestId) {
      batchRunHistory.value = []
      batchRunHistoryTotal.value = 0
    } else {
      batchRunHistory.value = [started]
      batchRunHistoryTotal.value = 1
    }
    showBatchRunner.value = false
    activeResponseTab.value = 'batch'
    if (savedRequestId) {
      await loadBatchRunHistory({ preferredRunId: started.id, force: true })
    }
    workspaceStatus.value = `${batchProtocolLabel.value}批次已開始：${started.totalCount} 筆`
    startBatchPolling()
  } catch (error) {
    batchStartError.value = readableError(error)
  } finally {
    batchStarting.value = false
  }
}

function validateBatchConfiguration() {
  const integerBetween = (value, min, max) => value !== null && value !== undefined && String(value).trim() !== ''
    && Number.isInteger(Number(value)) && Number(value) >= min && Number(value) <= max
  if (!integerBetween(batchTotalCount.value, 1, 2147483647)) throw new Error('批次總筆數必須為有效正整數。')
  if (!['CONCURRENCY', 'RESPONSE_INTERVAL', 'DEADLINE'].includes(batchMode.value)) throw new Error('請選擇批次執行模式。')
  if (batchMode.value !== 'RESPONSE_INTERVAL' && !integerBetween(batchMaxConcurrency.value, 1, 100)) throw new Error('最大併發數必須介於 1 到 100。')
  if (batchMode.value === 'RESPONSE_INTERVAL' && !integerBetween(batchIntervalMillis.value, 0, 300000)) throw new Error('回應後間隔必須介於 0 到 300000 毫秒。')
  if (batchMode.value === 'DEADLINE' && !integerBetween(batchDeadlineMillis.value, 1000, 3600000)) throw new Error('完成期限必須介於 1000 到 3600000 毫秒。')
}

function startBatchPolling() {
  stopBatchPolling()
  refreshBatchRun()
  batchPollTimer = window.setInterval(refreshBatchRun, 700)
}

function stopBatchPolling() {
  if (batchPollTimer !== null) {
    window.clearInterval(batchPollTimer)
    batchPollTimer = null
  }
}

async function refreshBatchRun() {
  if (!batchRun.value?.id || batchPolling.value) {
    return
  }
  batchPolling.value = true
  try {
    const [run, page] = await Promise.all([
      apiJson(`${batchApiBase()}/${batchRun.value.id}`),
      apiJson(`${batchApiBase()}/${batchRun.value.id}/items?page=${batchItemsPage.value}&size=${BATCH_ITEM_PAGE_SIZE}`),
    ])
    batchRun.value = run
    replaceBatchRunHistory(run)
    batchItems.value = page.items || []
    batchItemsTotal.value = page.totalItems || 0
    if (!batchItems.value.some((item) => item.id === selectedBatchItemId.value)) {
      selectedBatchItemId.value = null
    }
    if (!batchIsRunning.value) {
      stopBatchPolling()
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
    stopBatchPolling()
  } finally {
    batchPolling.value = false
  }
}

async function loadBatchRunHistory(options = {}) {
  if (!supportsBatch() || !selectedRequestId.value || (batchRunHistoryLoading.value && !options.force)) {
    return
  }
  const requestId = selectedRequestId.value
  const loadSequence = ++batchRunHistoryLoadSequence
  batchRunHistoryLoading.value = true
  try {
    const page = await apiJson(`${batchApiBase()}?requestId=${encodeURIComponent(requestId)}&page=${batchRunHistoryPage.value}&size=${BATCH_HISTORY_PAGE_SIZE}`)
    if (loadSequence !== batchRunHistoryLoadSequence || selectedRequestId.value !== requestId) {
      return
    }
    batchRunHistory.value = page.items || []
    batchRunHistoryTotal.value = page.totalItems || 0
    const preferredRunId = Object.hasOwn(options, 'preferredRunId')
      ? options.preferredRunId
      : (batchRun.value?.requestId === requestId ? batchRun.value.id : null)
    const selected = batchRunHistory.value.find((run) => String(run.id) === String(preferredRunId))
      || batchRunHistory.value[0]
    if (!selected) {
      batchRun.value = null
      batchItems.value = []
      batchItemsPage.value = 0
      batchItemsTotal.value = 0
      selectedBatchItemId.value = null
      return
    }
    if (selected.id === batchRun.value?.id) {
      return
    }
    await selectBatchRun(selected)
  } catch (error) {
    if (loadSequence === batchRunHistoryLoadSequence) {
      workspaceStatus.value = readableError(error)
    }
  } finally {
    if (loadSequence === batchRunHistoryLoadSequence) {
      batchRunHistoryLoading.value = false
    }
  }
}

async function selectBatchRunFromHistory(batchRunId) {
  const selected = batchRunHistory.value.find((run) => String(run.id) === String(batchRunId))
  if (selected) {
    await selectBatchRun(selected)
  }
}

async function exportBatchRunCsv() {
  if (!batchRun.value?.id || batchExporting.value) {
    return
  }
  batchExporting.value = true
  try {
    const response = await fetch(`${batchApiBase()}/${batchRun.value.id}/export.csv`)
    if (!response.ok) {
      const payload = await response.json()
      throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
    }
    downloadBlob(await response.blob(), `post-bubi-${requestType.value.toLowerCase().replace('_', '-')}-batch-${batchRun.value.id}.csv`)
    workspaceStatus.value = `Batch #${batchRun.value.id} 已匯出 CSV`
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    batchExporting.value = false
  }
}

async function clearCompletedBatchRuns() {
  if (!selectedRequestId.value || batchClearing.value) {
    return
  }
  const confirmed = window.confirm('確定清除本 Request 的所有已完成 Batch 記錄？進行中的批次會保留。此操作無法復原。')
  if (!confirmed) {
    return
  }
  batchClearing.value = true
  try {
    const result = await apiJson(`${batchApiBase()}?requestId=${encodeURIComponent(selectedRequestId.value)}`, { method: 'DELETE' })
    batchRunHistoryPage.value = 0
    await loadBatchRunHistory({ preferredRunId: batchIsRunning.value ? batchRun.value?.id : null })
    workspaceStatus.value = result.deletedCount ? `已清除 ${result.deletedCount} 筆 Batch 記錄` : '沒有可清除的已完成 Batch 記錄'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    batchClearing.value = false
  }
}

function clearBatchRunHistory() {
  stopBatchPolling()
  batchRunHistoryLoadSequence += 1
  batchRunHistoryLoading.value = false
  batchRun.value = null
  batchItems.value = []
  batchItemsPage.value = 0
  batchItemsTotal.value = 0
  selectedBatchItemId.value = null
  batchRunHistory.value = []
  batchRunHistoryPage.value = 0
  batchRunHistoryTotal.value = 0
}

async function selectBatchRun(selected) {
  if (selected.id === batchRun.value?.id) {
    return
  }
  stopBatchPolling()
  batchRun.value = selected
  batchItems.value = []
  batchItemsPage.value = 0
  batchItemsTotal.value = 0
  selectedBatchItemId.value = null
  await refreshBatchRun()
  if (batchIsRunning.value) {
    startBatchPolling()
  }
}

async function changeBatchHistoryPage(direction) {
  const page = batchRunHistoryPage.value + direction
  if (page < 0 || page * BATCH_HISTORY_PAGE_SIZE >= batchRunHistoryTotal.value) {
    return
  }
  batchRunHistoryPage.value = page
  await loadBatchRunHistory({ preferredRunId: null })
}

async function changeBatchItemsPage(direction) {
  if (batchPolling.value) {
    return
  }
  const page = batchItemsPage.value + direction
  if (page < 0 || page * BATCH_ITEM_PAGE_SIZE >= batchItemsTotal.value) {
    return
  }
  batchItemsPage.value = page
  selectedBatchItemId.value = null
  await refreshBatchRun()
}

function replaceBatchRunHistory(run) {
  const index = batchRunHistory.value.findIndex((entry) => entry.id === run.id)
  if (index >= 0) {
    batchRunHistory.value.splice(index, 1, run)
  }
}

function batchHistoryLabel(run) {
  return `#${run.id} · ${batchStatusLabel(run.status)} · ${formatDateTime(run.createdAt)} · ${run.totalCount} 筆`
}

async function cancelBatchRun() {
  if (!batchRun.value?.id || !batchIsRunning.value || batchCancelling.value) {
    return
  }
  batchCancelling.value = true
  try {
    batchRun.value = await apiJson(`${batchApiBase()}/${batchRun.value.id}/cancel`, { method: 'POST' })
    workspaceStatus.value = `已要求取消${batchProtocolLabel.value}批次`
    await refreshBatchRun()
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    batchCancelling.value = false
  }
}

function batchStatusLabel(status) {
  return {
    RUNNING: '進行中',
    COMPLETED: '已完成',
    DEADLINE_EXCEEDED: '期限結束',
    CANCELLED: '已取消',
    NOT_DISPATCHED: '未送出',
    SUCCESS: '成功',
    FAILED: '失敗',
  }[status] || status || '-'
}

function batchStatusClass(status) {
  return `batch-status-${String(status || '').toLowerCase()}`
}

function batchItemMetadata(item) {
  const metadata = item?.responseMetadata || item?.responseHeaders || []
  return metadata.length ? metadata.map((header) => `${header.name}: ${header.value}`).join('\n') : '尚無 Response Metadata'
}

function batchItemDecodedPayloads(item) {
  return item.decodedPayloads.map((payload) => {
    const headline = `${payload.key || 'payload'} · ${payload.charsets || '-'} / ${payload.format || '-'} / ${payload.length ?? 0} bytes`
    return `${headline}\n${payload.error || payload.text || ''}`
  }).join('\n\n')
}

function formatMillis(value) {
  return value == null ? '-' : `${value} ms`
}

async function sendHttpRequest(payload) {
  const fieldRuleError = fieldRuleValidationMessage()
  if (fieldRuleError) {
    errorText.value = fieldRuleError
    return
  }
  sending.value = true
  errorText.value = ''
  cancellationText.value = ''
  response.value = null
  const execution = startExecution()

  try {
    response.value = await apiJson('/api/http/execute', {
      method: 'POST',
      signal: execution.controller.signal,
      body: JSON.stringify(withExecutionId({ ...payload, requestId: execution.requestId }, execution.id)),
    })
    await loadHistory()
  } catch (error) {
    if (!isExecutionCancelled(error, execution)) {
      errorText.value = readableError(error)
      await loadHistory()
    }
  } finally {
    cacheCurrentResponse(execution.requestId)
    finishExecution(execution)
  }
}

async function sendGrpcRequest(payload) {
  const fieldRuleError = fieldRuleValidationMessage()
  if (fieldRuleError) {
    errorText.value = fieldRuleError
    return
  }
  sending.value = true
  errorText.value = ''
  cancellationText.value = ''
  response.value = null
  const execution = startExecution()

  try {
    response.value = await apiJson('/api/grpc/execute', {
      method: 'POST',
      signal: execution.controller.signal,
      body: JSON.stringify(withExecutionId(payload, execution.id)),
    })
  } catch (error) {
    if (!isExecutionCancelled(error, execution)) {
      errorText.value = readableError(error)
    }
  } finally {
    cacheCurrentResponse(execution.requestId)
    finishExecution(execution)
  }
}

async function previewGrpcBurRequest() {
  const fieldRuleError = fieldRuleValidationMessage()
  if (fieldRuleError) {
    workspaceStatus.value = fieldRuleError
    return
  }
  errorText.value = ''
  try {
    grpcBurPreview.value = await apiJson('/api/grpc-bur/preview', {
      method: 'POST',
      body: JSON.stringify(resolveExecutionPayload(grpcBurExecutePayload())),
    })
    workspaceStatus.value = 'gRPC BUR payload preview 已產生'
  } catch (error) {
    workspaceStatus.value = readableError(error)
  }
}

async function sendGrpcBurRequest(payload) {
  const fieldRuleError = fieldRuleValidationMessage()
  if (fieldRuleError) {
    errorText.value = fieldRuleError
    return
  }
  sending.value = true
  errorText.value = ''
  cancellationText.value = ''
  response.value = null
  const execution = startExecution()

  try {
    response.value = await apiJson('/api/grpc-bur/execute', {
      method: 'POST',
      signal: execution.controller.signal,
      body: JSON.stringify(withExecutionId(payload, execution.id)),
    })
    grpcBurPreview.value = response.value.requestPreview || null
  } catch (error) {
    if (!isExecutionCancelled(error, execution)) {
      errorText.value = readableError(error)
    }
  } finally {
    cacheCurrentResponse(execution.requestId)
    finishExecution(execution)
  }
}

function startExecution() {
  const execution = {
    id: window.crypto?.randomUUID?.() || `execution-${Date.now()}-${Math.random().toString(16).slice(2)}`,
    requestId: selectedRequestId.value,
    controller: new AbortController(),
  }
  activeExecution.value = execution
  return execution
}

function withExecutionId(payload, executionId) {
  return {
    ...payload,
    executionId,
  }
}

function finishExecution(execution) {
  if (activeExecution.value?.id === execution.id) {
    activeExecution.value = null
    cancelling.value = false
    sending.value = false
  }
}

function cacheCurrentResponse(requestId = selectedRequestId.value) {
  if (!requestId || (!response.value && !errorText.value && !cancellationText.value)) {
    return
  }
  responseCacheByRequestId.set(requestId, {
    response: response.value,
    errorText: errorText.value,
    cancellationText: cancellationText.value,
    activeResponseTab: activeResponseTab.value,
    grpcBurPreview: grpcBurPreview.value,
  })
}

function restoreCachedResponse(requestId) {
  const cached = responseCacheByRequestId.get(requestId)
  response.value = cached?.response || null
  errorText.value = cached?.errorText || ''
  cancellationText.value = cached?.cancellationText || ''
  activeResponseTab.value = cached?.activeResponseTab || 'body'
  grpcBurPreview.value = cached?.grpcBurPreview || null
  return Boolean(cached)
}

function clearCachedResponses(requests) {
  for (const request of requests) {
    responseCacheByRequestId.delete(request.id)
  }
}

async function cancelCurrentRequest() {
  const execution = activeExecution.value
  if (!execution || cancelling.value) {
    return
  }

  cancelling.value = true
  try {
    const result = await apiJson(`/api/executions/${encodeURIComponent(execution.id)}/cancel`, { method: 'POST' })
    if (result?.cancelled) {
      cancellationText.value = '請求已由使用者取消。'
      execution.controller.abort()
      workspaceStatus.value = '已取消送出中的請求'
    } else {
      workspaceStatus.value = '請求已完成，無需取消'
    }
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    if (activeExecution.value?.id === execution.id) {
      cancelling.value = false
    }
  }
}

function isExecutionCancelled(error, execution) {
  return execution.controller.signal.aborted || error?.name === 'AbortError'
}

function resolveExecutionPayload(payload) {
  const variables = new Map(
    (activeEnvironment.value?.variables || [])
      .filter((variable) => variable?.key?.trim())
      .map((variable) => [variable.key.trim(), variable.value || '']),
  )
  const unresolved = new Set()
  const circular = new Set()

  const resolveText = (value, resolving = new Set()) => String(value).replace(/{{\s*([^{}]+?)\s*}}/g, (placeholder, rawKey) => {
    const key = rawKey.trim()
    if (!variables.has(key)) {
      unresolved.add(key)
      return placeholder
    }
    if (resolving.has(key)) {
      circular.add(key)
      return placeholder
    }
    const nextResolving = new Set(resolving)
    nextResolving.add(key)
    return resolveText(variables.get(key), nextResolving)
  })

  const resolveValue = (value) => {
    if (typeof value === 'string') {
      return resolveText(value)
    }
    if (Array.isArray(value)) {
      return value.map(resolveValue)
    }
    if (value && typeof value === 'object') {
      return Object.fromEntries(Object.entries(value).map(([key, item]) => [key, resolveValue(item)]))
    }
    return value
  }

  const resolved = resolveValue(payload)
  if (circular.size) {
    throw new Error(`ENVIRONMENT_VARIABLE_CIRCULAR: Environment 變數循環引用：${[...circular].join(', ')}`)
  }
  if (unresolved.size) {
    const environmentName = activeEnvironment.value?.name || '未選擇 Environment'
    throw new Error(`ENVIRONMENT_VARIABLE_NOT_FOUND: ${environmentName} 找不到變數：${[...unresolved].join(', ')}`)
  }
  return resolved
}

async function loadHistory() {
  loadingHistory.value = true
  try {
    historyItems.value = await apiJson('/api/http/history')
  } catch (error) {
    workspaceStatus.value = readableError(error)
  } finally {
    loadingHistory.value = false
  }
}

function loadHistoryItem(item) {
  if (!confirmDiscardUnsavedChanges()) {
    return
  }
  clearBatchRunHistory()
  const payload = safeJsonParse(item.requestJson)
  requestType.value = 'HTTP'
  fieldRules.value = restoreFieldRules({ ...payload, fieldRules: payload.sourceFieldRules || payload.fieldRules, requestType: 'HTTP' })
  selectedRequestId.value = payload.requestId || null
  requestName.value = item.method && item.url ? `${item.method} ${item.url}` : '歷史紀錄'
  method.value = payload.method || item.method || 'GET'
  url.value = payload.url || item.url || 'http://localhost:18080/api/health'
  paramsText.value = nameValueToText(payload.params)
  headersText.value = nameValueToText(payload.headers)
  headerRows.value = restoreNameValueRows(payload.headers)
  restoreCookieEditor()
  restoreFixedWidthEditor()
  bodyType.value = payload.bodyType || 'none'
  bodyText.value = payload.body || ''
  formDataParts.value = restoreFormDataParts(payload.formData)
  responseDecodeRows.value = restoreNameValueRows(payload.responseDecodeRows)
  timeoutMillis.value = payload.timeoutMillis || 30000
  followRedirects.value = payload.followRedirects !== false
  ignoreSslVerification.value = payload.ignoreSslVerification !== false
  response.value = null
  errorText.value = ''
  cancellationText.value = ''
  markEditorSaved()
  activeRequestTab.value = 'params'
  workspaceStatus.value = '已載入 History request'
}

function editorPayload() {
  return {
    requestType: requestType.value,
    folderId: selectedFolderId.value,
    method: method.value,
    url: url.value,
    paramsText: paramsText.value,
    headersText: nameValueRowsToText(headerRows.value),
    headers: serializeNameValueRows(headerRows.value),
    ...(requestType.value === 'HTTP' ? { cookies: serializeCookieRows(cookieRows.value) } : {}),
    bodyType: bodyType.value,
    body: bodyText.value,
    formData: cleanFormDataParts(),
    responseDecodeRows: serializeNameValueRows(responseDecodeRows.value),
    timeoutMillis: timeoutMillis.value,
    followRedirects: followRedirects.value,
    ignoreSslVerification: ignoreSslVerification.value,
    grpcHost: grpcHost.value,
    grpcPort: grpcPort.value,
    grpcServiceName: grpcServiceName.value,
    grpcMethodName: grpcMethodName.value,
    grpcProtoId: grpcProtoId.value,
    grpcMetadataText: grpcMetadataText.value,
    grpcBody: grpcBodyText.value,
    grpcPlaintext: grpcPlaintext.value,
    grpcIgnoreTlsVerification: grpcIgnoreTlsVerification.value,
    grpcEncodePayloadDataBase64: grpcEncodePayloadDataBase64.value,
    grpcFixedWidth: grpcFixedWidth.value,
    grpcBurHost: grpcBurHost.value,
    grpcBurPort: grpcBurPort.value,
    grpcBurMetadataText: grpcBurMetadataText.value,
    grpcBurProtoId: grpcBurProtoId.value,
    grpcBurTcpipHeaderHex: grpcBurTcpipHeaderHex.value,
    grpcBurMcsHeader: grpcBurMcsHeader.value,
    grpcBurMessageLayout: grpcBurMessageLayout.value,
    grpcBurTotaBoxHex: grpcBurTotaBoxHex.value,
    grpcBurAutoUpdateTcpipLength: grpcBurAutoUpdateTcpipLength.value,
    grpcBurBasicLabel: grpcBurBasicLabel.value,
    grpcBurTextArea: grpcBurTextArea.value,
    grpcBurBasicLabelLength: grpcBurBasicLabelLength.value,
    grpcBurTextAreaLength: grpcBurTextAreaLength.value,
    grpcBurPadTextAreaRight: grpcBurPadTextAreaRight.value,
    grpcBurPlaintext: grpcBurPlaintext.value,
    grpcBurIgnoreTlsVerification: grpcBurIgnoreTlsVerification.value,
    grpcBurIncrementBasicLabelSequence: grpcBurIncrementBasicLabelSequence.value,
    grpcBurFillBasicLabelDayOfMonth: grpcBurFillBasicLabelDayOfMonth.value,
    fieldRules: fieldRules.value,
  }
}

function grpcExecutePayload() {
  return {
    host: grpcHost.value,
    port: grpcPort.value,
    plaintext: grpcPlaintext.value,
    ignoreTlsVerification: grpcIgnoreTlsVerification.value,
    encodePayloadDataBase64: grpcEncodePayloadDataBase64.value,
    fixedWidth: grpcFixedWidth.value.enabled ? grpcFixedWidth.value : null,
    fieldRules: fieldRules.value,
    metadata: parseNameValueLines(grpcMetadataText.value),
    protoId: grpcProtoId.value || null,
    serviceName: grpcServiceName.value,
    methodName: grpcMethodName.value,
    body: grpcFixedWidth.value.enabled ? fixedWidthSourceBody(grpcBodyText.value) : grpcBodyText.value,
    timeoutMillis: timeoutMillis.value,
  }
}

function restoreFixedWidthEditor(value) {
  grpcFixedWidth.value = restoreFixedWidth(value)
  grpcBodyView.value = grpcFixedWidth.value.enabled ? 'fields' : 'json'
  grpcFixedWidthPreview.value = null
  grpcFixedWidthError.value = ''
}

function toggleGrpcFixedWidth() {
  grpcBodyView.value = grpcFixedWidth.value.enabled ? 'fields' : 'json'
  if (grpcFixedWidth.value.enabled) {
    grpcEncodePayloadDataBase64.value = true
    grpcBodyText.value = fixedWidthSourceBody(grpcBodyText.value, true)
  }
}

async function loadFixedWidthResources() {
  try {
    const [label, formats] = await Promise.all([
      apiJson('/api/grpc/fixed-width/label'), apiJson('/api/grpc/text-formats'),
    ])
    fixedLabelDefinition.value = label
    textFormatOptions.value = formats
  } catch (error) {
    grpcFixedWidthError.value = readableError(error)
  }
}

function navigateWorkspacePage(page) {
  if (formatPage.value === page) return true
  if (formatPage.value && !textFormatManager.value?.canLeave()) return false
  formatPage.value = page
  mobileNavigationOpen.value = false
  window.location.hash = page ? '/formats' : '/workspace'
  if (!page) loadFixedWidthResources()
  return true
}

function focusActiveWorkspace() {
  document.getElementById(formatPage.value ? 'format-manager' : 'request-editor')?.focus()
}

function handleWorkspacePageHash() {
  const page = window.location.hash === '#/formats'
  if (page === formatPage.value) return
  if (formatPage.value && !textFormatManager.value?.canLeave()) {
    window.history.replaceState(null, '', '#/formats')
    return
  }
  formatPage.value = page
  mobileNavigationOpen.value = false
  if (!page) loadFixedWidthResources()
}

function openTextFormats(copyCurrent) {
  if (formatPage.value) return
  textFormatSeed.value = copyCurrent ? { name: grpcFixedWidth.value.name || '未命名 Text', fields: textDefinitions(grpcFixedWidth.value) } : null
  navigateWorkspacePage(true)
}

async function migrateFixedLabel() {
  if (grpcFixedWidthLoading.value) return
  const state = snapshotEditorState()
  grpcFixedWidthLoading.value = true
  grpcFixedWidthError.value = ''
  try {
    const result = await apiJson('/api/grpc/fixed-width/migrate-label', { method: 'POST', body: JSON.stringify(grpcFixedWidth.value) })
    if (snapshotEditorState() !== state) throw new Error('測案已變更，未套用 Label 拆分結果。')
    grpcFixedWidth.value = restoreFixedWidth(result)
    workspaceStatus.value = '已拆分固定 Label（未儲存）'
  } catch (error) { grpcFixedWidthError.value = readableError(error) }
  finally { grpcFixedWidthLoading.value = false }
}

async function selectFixedTextFormat(id) {
  if (grpcFixedWidthLoading.value || id === 'snapshot') return
  const format = textFormatOptions.value.find((item) => String(item.id) === id)
  if (!format || !fixedLabelDefinition.value) return
  if (grpcFixedWidth.value.fields.length && !window.confirm('重新選取 Text 格式？只保留 key、型態與長度相容的欄位值，其餘欄位會清空。')) return
  const state = snapshotEditorState()
  grpcFixedWidthLoading.value = true
  grpcFixedWidthError.value = ''
  try {
    let source = grpcFixedWidth.value
    if (source.layout !== LABEL_TEXT_LAYOUT && source.fields[0]?.key === 'LABEL' && Number(source.fields[0]?.length) === 168) {
      source = await apiJson('/api/grpc/fixed-width/migrate-label', { method: 'POST', body: JSON.stringify(source) })
    }
    if (snapshotEditorState() !== state) throw new Error('測案已變更，未套用 Text 格式。')
    grpcFixedWidth.value = applyTextFormat(fixedLabelDefinition.value, format, source)
    grpcBodyView.value = 'fields'
    grpcEncodePayloadDataBase64.value = true
    grpcBodyText.value = fixedWidthSourceBody(grpcBodyText.value, true)
  } catch (error) { grpcFixedWidthError.value = readableError(error) }
  finally { grpcFixedWidthLoading.value = false }
}

async function runFixedWidthAction(action, sourceEncoding = 'UTF8') {
  if (grpcFixedWidthLoading.value || !grpcFixedWidth.value.enabled) return
  const state = snapshotEditorState()
  const environment = executionEnvironmentState()
  grpcFixedWidthLoading.value = true
  grpcFixedWidthError.value = ''
  try {
    const request = grpcExecutePayload()
    request.fieldRules = []
    if (action === 'import-body') request.body = grpcBodyText.value
    const query = action === 'import-body' ? `?sourceEncoding=${encodeURIComponent(sourceEncoding)}` : ''
    const result = await apiJson(`/api/grpc/fixed-width/${action}${query}`, {
      method: 'POST', body: JSON.stringify(resolveExecutionPayload(request)),
    })
    if (snapshotEditorState() !== state || executionEnvironmentState() !== environment) throw new Error('測案或 Environment 已變更，請重新操作。')
    if (action === 'import-body') {
      grpcFixedWidth.value = restoreFixedWidth(result)
      workspaceStatus.value = `已依 ${sourceEncoding === 'BUR' ? 'BUR' : 'UTF-8'} 從 Body 帶入定長欄位（未儲存）；送出仍使用 UTF-8`
    } else grpcFixedWidthPreview.value = result
  } catch (error) {
    grpcFixedWidthError.value = readableError(error)
  } finally {
    grpcFixedWidthLoading.value = false
  }
}

function grpcBurExecutePayload() {
  return {
    host: grpcBurHost.value,
    port: grpcBurPort.value,
    plaintext: grpcBurPlaintext.value,
    ignoreTlsVerification: grpcBurIgnoreTlsVerification.value,
    metadataText: grpcBurMetadataText.value,
    protoId: grpcBurProtoId.value || null,
    tcpipHeaderHex: grpcBurTcpipHeaderHex.value,
    mcsHeader: grpcBurMcsHeader.value,
    basicLabel: grpcBurBasicLabel.value,
    textArea: grpcBurTextArea.value,
    timeoutMillis: timeoutMillis.value,
    settings: {
      mcsHeaderLength: 72,
      messageLayout: grpcBurMessageLayout.value,
      totaBoxHex: grpcBurTotaBoxHex.value,
      autoUpdateTcpipLength: grpcBurAutoUpdateTcpipLength.value,
      basicLabelLength: grpcBurBasicLabelLength.value,
      textAreaLength: grpcBurTextAreaLength.value || null,
      padTextAreaRight: grpcBurPadTextAreaRight.value,
      incrementBasicLabelSequence: grpcBurIncrementBasicLabelSequence.value,
      fillBasicLabelDayOfMonth: grpcBurFillBasicLabelDayOfMonth.value,
      fieldRules: fieldRules.value,
    },
  }
}

function supportsBatch() {
  return ['HTTP', 'GRPC', 'GRPC_BUR'].includes(requestType.value)
}

function batchApiBase() {
  return requestType.value === 'GRPC_BUR' ? '/api/grpc-bur/batch-runs'
    : requestType.value === 'GRPC' ? '/api/grpc/batch-runs'
      : '/api/http/batch-runs'
}

function batchExecutePayload() {
  return batchExecutePayloadForRules(batchUseFieldRules.value)
}

function batchExecutePayloadForRules(useRules) {
  if (requestType.value === 'GRPC_BUR') {
    const payload = grpcBurExecutePayload()
    if (!useRules) {
      payload.settings = {
        ...payload.settings,
        fieldRules: [],
      }
    }
    return resolveExecutionPayload(payload)
  }
  if (requestType.value === 'GRPC') {
    const payload = grpcExecutePayload()
    if (!useRules) payload.fieldRules = []
    return resolveExecutionPayload(payload)
  }
  return httpExecutionPayload(resolveExecutionPayload, useRules)
}

function batchRequestProperty(payload) {
  if (requestType.value === 'GRPC_BUR') return { grpcBurRequest: payload }
  if (requestType.value === 'GRPC') return { grpcRequest: payload }
  return { httpRequest: payload }
}

function httpExecutionPayload(resolve, useRules = true) {
  return withRequestCookies({
    requestId: selectedRequestId.value,
    method: method.value,
    url: url.value,
    params: parseNameValueLines(paramsText.value),
    headers: cleanNameValueRows(headerRows.value),
    bodyType: bodyType.value,
    body: bodyType.value === 'none' ? '' : bodyText.value,
    formData: bodyType.value === 'form-data' ? cleanFormDataParts() : [],
    timeoutMillis: timeoutMillis.value,
    followRedirects: followRedirects.value,
    ignoreSslVerification: ignoreSslVerification.value,
    fieldRules: useRules ? fieldRules.value : [],
  }, cookieRows.value, resolve)
}

function folderRows(collection) {
  const folders = [...(collection?.folders || [])]
  const childrenByParent = new Map()
  for (const folder of folders) {
    const key = folder.parentFolderId || null
    const children = childrenByParent.get(key) || []
    children.push(folder)
    childrenByParent.set(key, children)
  }

  for (const children of childrenByParent.values()) {
    children.sort(compareBySortOrder)
  }

  const rows = []
  const append = (parentId, depth) => {
    for (const folder of childrenByParent.get(parentId) || []) {
      rows.push({ ...folder, depth })
      append(folder.id, depth + 1)
    }
  }
  append(null, 0)
  return rows
}

function requestsInFolder(collection, folderId) {
  return [...(collection?.requests || [])]
    .filter((request) => (request.folderId || null) === (folderId || null))
    .sort(compareBySortOrder)
}

function folderExists(folderId) {
  return collections.value.some((collection) => {
    return (collection.folders || []).some((folder) => folder.id === folderId)
  })
}

function nextFolderSortOrder(collectionId) {
  const collection = collections.value.find((item) => item.id === collectionId)
  return (collection?.folders || []).length + 1
}

function compareBySortOrder(left, right) {
  const leftSort = Number.isFinite(left.sortOrder) ? left.sortOrder : 0
  const rightSort = Number.isFinite(right.sortOrder) ? right.sortOrder : 0
  if (leftSort !== rightSort) {
    return leftSort - rightSort
  }
  return left.id - right.id
}

function loadPayloadToEditor(payload) {
  requestType.value = payload.requestType || 'HTTP'
  method.value = payload.method || 'GET'
  url.value = payload.url || 'http://localhost:18080/api/health'
  paramsText.value = payload.paramsText || ''
  headersText.value = payload.headersText || ''
  headerRows.value = restoreNameValueRows(payload.headers || parseNameValueLines(payload.headersText || ''))
  restoreCookieEditor(requestType.value === 'HTTP' ? payload.cookies : undefined)
  bodyType.value = payload.bodyType || 'none'
  bodyText.value = payload.body || ''
  formDataParts.value = restoreFormDataParts(payload.formData)
  responseDecodeRows.value = restoreNameValueRows(payload.responseDecodeRows)
  timeoutMillis.value = payload.timeoutMillis || 30000
  followRedirects.value = payload.followRedirects !== false
  ignoreSslVerification.value = payload.ignoreSslVerification !== false
  grpcHost.value = payload.grpcHost || 'localhost'
  grpcPort.value = payload.grpcPort === undefined || payload.grpcPort === null || payload.grpcPort === '' ? '50051' : String(payload.grpcPort)
  grpcServiceName.value = payload.grpcServiceName || ''
  grpcMethodName.value = payload.grpcMethodName || ''
  grpcProtoId.value = payload.grpcProtoId || ''
  grpcMetadataText.value = payload.grpcMetadataText || ''
  grpcBodyText.value = payload.grpcBody || '{}'
  grpcPlaintext.value = payload.grpcPlaintext !== false
  grpcIgnoreTlsVerification.value = payload.grpcIgnoreTlsVerification === true
  grpcEncodePayloadDataBase64.value = payload.grpcEncodePayloadDataBase64 === true
  restoreFixedWidthEditor(payload.grpcFixedWidth)
  grpcBurHost.value = payload.grpcBurHost || '10.1.11.34'
  grpcBurPort.value = payload.grpcBurPort === undefined || payload.grpcBurPort === null || payload.grpcBurPort === '' ? '50003' : String(payload.grpcBurPort)
  grpcBurMetadataText.value = payload.grpcBurMetadataText || ''
  grpcBurProtoId.value = payload.grpcBurProtoId || ''
  grpcBurTcpipHeaderHex.value = payload.grpcBurTcpipHeaderHex || '0F 0F 0F 00 02 65 01 F0 F0 F0 0B 0F'
  grpcBurMcsHeader.value = payload.grpcBurMcsHeader || ''
  grpcBurMessageLayout.value = payload.grpcBurMessageLayout || 'MCS'
  grpcBurTotaBoxHex.value = payload.grpcBurTotaBoxHex ?? '00 00 00 00 00 00'
  grpcBurAutoUpdateTcpipLength.value = payload.grpcBurAutoUpdateTcpipLength === true
  const basicLabelLength = payload.grpcBurBasicLabelLength || 158
  const storedBasicLabel = payload.grpcBurBasicLabel || '983000020260708000000000000000  00  NM00100S00                    000000000000000000000080000000000000000000  000                00000000  0   000000000000000'
  grpcBurBasicLabel.value = storedBasicLabel.length > basicLabelLength && storedBasicLabel.slice(basicLabelLength).trim() === ''
    ? storedBasicLabel.slice(0, basicLabelLength)
    : storedBasicLabel
  grpcBurTextArea.value = payload.grpcBurTextArea || 'yoman   00000000000000123         4000000'
  grpcBurBasicLabelLength.value = basicLabelLength
  grpcBurTextAreaLength.value = payload.grpcBurTextAreaLength || 0
  grpcBurPadTextAreaRight.value = payload.grpcBurPadTextAreaRight !== false
  grpcBurPlaintext.value = payload.grpcBurPlaintext !== false
  grpcBurIgnoreTlsVerification.value = payload.grpcBurIgnoreTlsVerification === true
  grpcBurIncrementBasicLabelSequence.value = payload.grpcBurIncrementBasicLabelSequence === true
  grpcBurFillBasicLabelDayOfMonth.value = payload.grpcBurFillBasicLabelDayOfMonth === true
  fieldRules.value = restoreFieldRules(payload)
  grpcBurPreview.value = null
  response.value = null
  errorText.value = ''
  cancellationText.value = ''
}

function restoreFieldRules(payload) {
  if (Array.isArray(payload.fieldRules)) {
    return payload.fieldRules.map((rule) => ({
      ...newFieldRuleForType(payload.requestType || 'HTTP'),
      ...rule,
      color: ruleColor(rule.color),
    }))
  }
  if (payload.requestType !== 'GRPC_BUR' || payload.grpcBurMessageLayout === 'TOTA_BOX') {
    return []
  }
  return [
    {
      ...newFieldRuleForType('GRPC_BUR'),
      id: 'legacy-basic-label-sequence',
      name: '交易代號',
      enabled: payload.grpcBurIncrementBasicLabelSequence === true,
      color: '#AB005F',
      action: 'INCREMENT',
      start: 8,
      end: 14,
    },
    {
      ...newFieldRuleForType('GRPC_BUR'),
      id: 'legacy-basic-label-fixed',
      name: '固定欄位',
      enabled: true,
      color: '#2E9B6B',
      action: 'NONE',
      start: 37,
      end: 46,
    },
    {
      ...newFieldRuleForType('GRPC_BUR'),
      id: 'legacy-basic-label-day',
      name: '交易日',
      enabled: payload.grpcBurFillBasicLabelDayOfMonth === true,
      color: '#3484D4',
      action: 'TODAY_DD',
      start: 88,
      end: 89,
    },
  ]
}

async function apiJson(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
  })

  if (response.status === 204) {
    return null
  }

  const payload = await response.json()
  if (!response.ok) {
    throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
  }
  return payload
}

function addFormDataPart() {
  formDataParts.value.push(newFormDataPart())
}

function removeFormDataPart(id) {
  formDataParts.value = formDataParts.value.filter((part) => part.id !== id)
  if (!formDataParts.value.length) {
    addFormDataPart()
  }
}

function resetFormDataFile(part) {
  part.fileId = ''
  part.fileName = ''
  part.contentType = ''
  part.sizeBytes = 0
  if (part.type === 'text') {
    part.value = part.value || ''
  }
}

async function uploadFormDataFile(part, event) {
  const file = event.target.files?.[0]
  if (!file) {
    return
  }

  try {
    const formData = new FormData()
    formData.append('file', file)
    const uploaded = await uploadFile(formData)
    part.fileId = uploaded.fileId
    part.fileName = uploaded.originalFilename
    part.contentType = uploaded.contentType
    part.sizeBytes = uploaded.sizeBytes
    workspaceStatus.value = `檔案已上傳：${uploaded.originalFilename}`
  } catch (error) {
    workspaceStatus.value = readableError(error)
    event.target.value = ''
  }
}

async function uploadFile(formData) {
  const response = await fetch('/api/files', {
    method: 'POST',
    body: formData,
  })
  const payload = await response.json()
  if (!response.ok) {
    throw new Error(`${payload.code || response.status}: ${payload.message || response.statusText}`)
  }
  return payload
}

function cleanFormDataParts() {
  return formDataParts.value
    .map((part) => ({
      type: part.type,
      name: part.name.trim(),
      value: part.value,
      fileId: part.fileId,
      fileName: part.fileName,
      contentType: part.contentType,
      enabled: true,
    }))
    .filter((part) => part.name)
    .filter((part) => part.type !== 'file' || part.fileId)
}

function restoreFormDataParts(parts) {
  if (!Array.isArray(parts) || !parts.length) {
    return [newFormDataPart()]
  }
  return parts.map((part) => ({
    id: nextFormDataId(),
    type: part.type === 'file' ? 'file' : 'text',
    name: part.name || '',
    value: part.value || '',
    fileId: part.fileId || '',
    fileName: part.fileName || '',
    contentType: part.contentType || '',
    sizeBytes: part.sizeBytes || 0,
  }))
}

function newFormDataPart() {
  return {
    id: nextFormDataId(),
    type: 'text',
    name: '',
    value: '',
    fileId: '',
    fileName: '',
    contentType: '',
    sizeBytes: 0,
  }
}

function nextFormDataId() {
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function openRawHeadersImport() {
  if (requestType.value !== 'HTTP') return
  rawHeadersText.value = ''
  rawHeadersMode.value = 'merge'
  rawHeadersRequestId = selectedRequestId.value
  showRawHeadersImport.value = true
}

function closeRawHeadersImport() {
  showRawHeadersImport.value = false
  rawHeadersText.value = ''
  rawHeadersMode.value = 'merge'
  rawHeadersRequestId = null
}

function importRawHeaders() {
  if (!showRawHeadersImport.value || !canImportRawHeaders.value || requestType.value !== 'HTTP'
    || selectedRequestId.value !== rawHeadersRequestId) return
  const incoming = rawHeadersPreview.value.headers.map((row) => newNameValueRow(row.name, row.value))
  headerRows.value = combineRawHeaders(headerRows.value, incoming, rawHeadersMode.value)
  if (!headersExpanded.value) toggleHeadersPanel()
  endHeaderDrag()
  workspaceStatus.value = `已匯入 ${incoming.length} 筆 Header`
  closeRawHeadersImport()
}

function addHeaderRow() {
  headerRows.value.push(newNameValueRow())
}

function restoreCookieEditor(entries) {
  cookieValuesVisible.value = false
  cookieRows.value = Array.isArray(entries) ? entries.flatMap((entry) => {
    const name = typeof entry?.name === 'string' ? entry.name : ''
    const value = typeof entry?.value === 'string' ? entry.value : ''
    return name.trim() || value ? [newNameValueRow(name, value, entry.enabled !== false)] : []
  }) : []
}

async function addCookieRow() {
  const row = newNameValueRow()
  cookieRows.value.push(row)
  await nextTick()
  document.getElementById(`cookie-name-${row.id}`)?.focus()
}

function removeCookieRow(id) {
  cookieRows.value = cookieRows.value.filter((row) => row.id !== id)
  if (!cookieRows.value.length) cookieValuesVisible.value = false
}

function cookieValidationMessage() {
  if (requestType.value !== 'HTTP') return ''
  const index = cookieRowErrors.value.findIndex(Boolean)
  return index < 0 ? '' : `第 ${index + 1} 筆 Cookie：${cookieRowErrors.value[index]}`
}

function removeHeaderRow(id) {
  headerRows.value = headerRows.value.filter((row) => row.id !== id)
  if (!headerRows.value.length) {
    addHeaderRow()
  }
}

function startHeaderDrag(id, event) {
  draggingHeaderRowId.value = id
  headerDropTargetId.value = ''
  if (event?.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', id)
  }
}

function markHeaderDropTarget(id) {
  if (draggingHeaderRowId.value && draggingHeaderRowId.value !== id) {
    headerDropTargetId.value = id
  }
}

function clearHeaderDropTarget(id) {
  if (headerDropTargetId.value === id) {
    headerDropTargetId.value = ''
  }
}

function endHeaderDrag() {
  draggingHeaderRowId.value = ''
  headerDropTargetId.value = ''
}

function dropHeaderRow(targetId) {
  const draggedId = draggingHeaderRowId.value
  endHeaderDrag()
  if (!draggedId || draggedId === targetId) {
    return
  }
  headerRows.value = reorderRowsById(headerRows.value, draggedId, targetId)
}

function reorderRowsById(rows, draggedId, targetId) {
  const ordered = [...rows]
  const draggedIndex = ordered.findIndex((row) => row.id === draggedId)
  const targetIndex = ordered.findIndex((row) => row.id === targetId)
  if (draggedIndex < 0 || targetIndex < 0) {
    return ordered
  }
  const [dragged] = ordered.splice(draggedIndex, 1)
  ordered.splice(targetIndex, 0, dragged)
  return ordered
}

function newNameValueRow(name = '', value = '', enabled = true) {
  return {
    id: nextFormDataId(),
    enabled,
    name,
    value,
  }
}

function restoreNameValueRows(entries) {
  if (!Array.isArray(entries) || !entries.length) {
    return [newNameValueRow()]
  }
  const rows = entries.map((entry) => newNameValueRow(
    entry?.name || '',
    entry?.value || '',
    entry?.enabled !== false,
  ))
  return rows.length ? rows : [newNameValueRow()]
}

function cleanNameValueRows(rows) {
  return rows
    .map((row) => ({
      name: (row.name || '').trim(),
      value: row.value || '',
      enabled: row.enabled !== false,
    }))
    .filter((row) => row.name)
    .filter((row) => row.enabled)
}

function serializeNameValueRows(rows) {
  return rows
    .map((row) => ({
      name: (row.name || '').trim(),
      value: row.value || '',
      enabled: row.enabled !== false,
    }))
    .filter((row) => row.name)
}

function nameValueRowsToText(rows) {
  return cleanNameValueRows(rows)
    .map((row) => `${row.name}=${row.value || ''}`)
    .join('\n')
}

function addResponseDecodeRow() {
  responseDecodeRows.value.push(newNameValueRow())
}

function removeResponseDecodeRow(id) {
  responseDecodeRows.value = responseDecodeRows.value.filter((row) => row.id !== id)
  if (!responseDecodeRows.value.length) {
    addResponseDecodeRow()
  }
}

function cleanResponseDecodeRows() {
  return responseDecodeRows.value
    .map((row) => ({
      name: (row.name || '').trim(),
      value: row.value || '',
      enabled: row.enabled !== false,
    }))
    .filter((row) => row.name)
    .filter((row) => row.enabled)
}

function decodeResponseFields() {
  const configs = cleanResponseDecodeRows()
  if (!configs.length || !rawResponseBody.value) {
    return []
  }
  const parsed = tryJsonParse(rawResponseBody.value)
  const source = parsed && typeof parsed === 'object' ? parsed : rawResponseBody.value
  return configs.flatMap((config) => {
    const matches = resolveJsonPath(source, config.name)
    if (!matches.length) {
      return [{
        configPath: config.name,
        matchPath: config.name,
        label: config.value || config.name,
        decoded: '',
        original: '',
        error: '找不到指定欄位',
      }]
    }
    return matches.map((match) => {
      const decoded = decodeBase64Text(match.value)
      return {
        configPath: config.name,
        matchPath: match.path,
        label: config.value || config.name,
        decoded: decoded.error ? '' : prettyText(decoded.value),
        original: typeof match.value === 'string' ? match.value : JSON.stringify(match.value),
        error: decoded.error,
      }
    })
  })
}

function decodeGrpcBurResponseFields() {
  return decodeGrpcPayloadResponseFields(grpcBurDecodedPayloads.value)
}

function decodeGrpcPayloadResponseFields(decodedPayloads) {
  const parsed = tryJsonParse(rawResponseBody.value)
  const payloads = parsed?.payload
  if (!payloads || typeof payloads !== 'object' || Array.isArray(payloads)) {
    return []
  }
  return decodedPayloads.map((payload) => {
    const source = payloads[payload.key]
    const original = typeof source?.data === 'string' ? source.data : ''
    return {
      configPath: `payload.${payload.key}.data`,
      matchPath: `$.payload.${payload.key}.data`,
      label: `payload ${payload.key}`,
      decoded: prettyText(payload.text || ''),
      original,
      error: payload.error || (original ? '' : '找不到 payload data 欄位'),
    }
  })
}

function resolveJsonPath(source, path) {
  const normalizedPath = path.trim()
  if (!normalizedPath) {
    return []
  }
  if (normalizedPath === '$') {
    return [{ path: '$', value: source }]
  }
  const tokens = parseJsonPath(normalizedPath)
  if (!tokens.length) {
    return []
  }
  let matches = [{ path: '$', value: source }]
  for (const token of tokens) {
    matches = matches.flatMap((match) => resolveJsonPathToken(match, token))
  }
  return matches
}

function parseJsonPath(path) {
  const normalized = path.startsWith('$.') ? path.slice(2) : path.startsWith('$') ? path.slice(1) : path
  const tokens = []
  let buffer = ''
  for (let index = 0; index < normalized.length; index += 1) {
    const char = normalized[index]
    if (char === '.') {
      if (buffer) {
        tokens.push({ type: 'key', value: buffer })
        buffer = ''
      }
      continue
    }
    if (char === '[') {
      if (buffer) {
        tokens.push({ type: 'key', value: buffer })
        buffer = ''
      }
      const endIndex = normalized.indexOf(']', index)
      if (endIndex < 0) {
        return []
      }
      const rawToken = normalized.slice(index + 1, endIndex).trim()
      if (rawToken === '*') {
        tokens.push({ type: 'wildcard' })
      } else if (/^\d+$/.test(rawToken)) {
        tokens.push({ type: 'index', value: Number(rawToken) })
      } else {
        tokens.push({ type: 'key', value: rawToken.replace(/^['"]|['"]$/g, '') })
      }
      index = endIndex
      continue
    }
    buffer += char
  }
  if (buffer) {
    tokens.push({ type: 'key', value: buffer })
  }
  return tokens
}

function resolveJsonPathToken(match, token) {
  const value = match.value
  if (token.type === 'key') {
    if (value && typeof value === 'object' && Object.prototype.hasOwnProperty.call(value, token.value)) {
      return [{ path: `${match.path}.${token.value}`, value: value[token.value] }]
    }
    return []
  }
  if (token.type === 'index') {
    if (Array.isArray(value) && token.value < value.length) {
      return [{ path: `${match.path}[${token.value}]`, value: value[token.value] }]
    }
    return []
  }
  if (token.type === 'wildcard') {
    if (Array.isArray(value)) {
      return value.map((item, index) => ({ path: `${match.path}[${index}]`, value: item }))
    }
    if (value && typeof value === 'object') {
      return Object.entries(value).map(([key, item]) => ({ path: `${match.path}.${key}`, value: item }))
    }
  }
  return []
}

function decodeBase64Text(value) {
  if (typeof value !== 'string' || !value.trim()) {
    return { error: '欄位不是可解碼的 base64 字串' }
  }
  try {
    const binary = window.atob(value.trim())
    const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0))
    return { value: new TextDecoder('utf-8', { fatal: false }).decode(bytes) }
  } catch (error) {
    return { error: 'base64 解碼失敗' }
  }
}

function nameValueToText(entries) {
  if (!Array.isArray(entries)) {
    return ''
  }
  return entries
    .filter((entry) => entry && entry.name)
    .map((entry) => `${entry.name}=${entry.value || ''}`)
    .join('\n')
}

function formatDateTime(value) {
  if (!value) {
    return ''
  }
  return new Date(value).toLocaleString('zh-TW', {
    timeZone: 'Asia/Taipei',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  })
}

function parseNameValueLines(text) {
  return text
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean)
    .filter((line) => !line.startsWith('#'))
    .map((line) => {
      const delimiterIndex = line.indexOf('=')
      if (delimiterIndex < 0) {
        return { name: line, value: '', enabled: true }
      }
      return {
        name: line.slice(0, delimiterIndex).trim(),
        value: line.slice(delimiterIndex + 1).trim(),
        enabled: true,
      }
    })
    .filter((entry) => entry.name)
}

function safeJsonParse(text) {
  try {
    return JSON.parse(text || '{}')
  } catch {
    return {}
  }
}

function tryJsonParse(text) {
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}

function readableError(error) {
  return error instanceof Error ? error.message : String(error)
}

function prettyText(text) {
  if (!text) return ''
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

function isResponseError(payload) {
  if (!payload) {
    return false
  }
  if (requestType.value === 'GRPC' || requestType.value === 'GRPC_BUR') {
    return payload.statusCode && payload.statusCode !== 'OK'
  }
  return Number(payload.statusCode || 0) >= 400
}
</script>
