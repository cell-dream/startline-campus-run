(function () {
  const SL = window.SL;
  const ctx = SL.ctx();
  const fileInput = document.getElementById('upload-file');
  const categoryInput = document.getElementById('upload-category');
  const nameEl = document.getElementById('upload-file-name');
  const tableEl = document.getElementById('files-table');
  const pagerEl = document.getElementById('files-pager');
  const qCategory = document.getElementById('q-category');
  const headEl = document.getElementById('files-head');

  const RULES = {
    attachment: { exts: ['.jpg', '.jpeg', '.png', '.gif', '.webp', '.pdf'], max: 5 * 1024 * 1024, label: '5MB' },
    cover: { exts: ['.jpg', '.jpeg', '.png'], max: 2 * 1024 * 1024, label: '2MB' },
    avatar: { exts: ['.jpg', '.jpeg', '.png'], max: 2 * 1024 * 1024, label: '2MB' }
  };
  const CATEGORY_LABEL = { attachment: '附件', cover: '封面', avatar: '头像' };

  let page = 1;
  let size = 10;
  let uploading = false;

  function extOf(name) {
    const dot = name.lastIndexOf('.');
    return dot < 0 ? '' : name.slice(dot).toLowerCase();
  }

  function isAdmin() {
    return window.STARTLINE && window.STARTLINE.user && Number(window.STARTLINE.user.role) === 1;
  }

  function validateLocal(file) {
    const rule = RULES[categoryInput.value] || RULES.attachment;
    const name = file.name || '';
    const ext = extOf(name);
    if (rule.exts.indexOf(ext) < 0) {
      SL.toast('文件类型不合规，仅支持：' + rule.exts.join(','), 'error');
      return false;
    }
    if (file.size <= 0) {
      SL.toast('文件内容为空，请重新选择文件', 'error');
      return false;
    }
    if (file.size > rule.max) {
      SL.toast('文件大小不能超过 ' + rule.label + '，当前 ' + SL.esc(file.name), 'error');
      return false;
    }
    if (/[<>|"?*\\/\x00-\x1f]/.test(name)) {
      SL.toast('文件名含特殊字符，上传时将自动清洗', 'warning');
    }
    return true;
  }

  async function upload() {
    if (uploading) return;
    const raw = fileInput.files && fileInput.files[0];
    if (!raw) {
      SL.toast('请先选择要上传的文件', 'error');
      return;
    }
    if (!validateLocal(raw)) return;
    uploading = true;
    try {
      const form = new FormData();
      form.append('file', raw);
      form.append('category', categoryInput.value);
      const data = await SL.api.post('/files/upload', form);
      SL.toast('上传成功：' + (data.originalName || raw.name), 'success');
      fileInput.value = '';
      nameEl.hidden = true;
      page = 1;
      await load();
    } catch (e) {
      /* 统一提示 */
    } finally {
      uploading = false;
    }
  }

  function openPreview(file) {
    const url = ctx + file.previewUrl;
    const dlg = SL.openDialog({
      title: '图片预览：' + file.originalName,
      width: '680px',
      html: '<div style="text-align:center"><img src="' + SL.esc(url) + '" alt="' + SL.esc(file.originalName) +
        '" style="max-width:100%;max-height:68vh;object-fit:contain" /></div>' +
        '<div style="margin-top:10px;color:#606266;font-size:12px">相对路径：' + SL.esc(file.relativePath) +
        '　|　大小：' + SL.esc(file.fileSizeLabel) + '</div>',
      footerHtml: '<a class="el-button el-button--primary" href="' + SL.esc(ctx + file.downloadUrl) +
        '" download="' + SL.esc(file.originalName) + '">下载原文件</a>' +
        '<button type="button" class="el-button" data-dialog-close>关闭</button>'
    });
    return dlg;
  }

  function render(rows) {
    SL.renderTable(tableEl, {
      columns: [
        {
          label: '预览',
          align: 'center',
          width: '72px',
          render: function (row) {
            if (row.isImage) {
              return '<img src="' + SL.esc(ctx + row.previewUrl) + '" alt="' + SL.esc(row.originalName) +
                '" data-preview="' + row.id + '" style="width:42px;height:42px;object-fit:cover;border-radius:4px;cursor:pointer;border:1px solid #ebeef5" />';
            }
            return '<span class="el-tag el-tag--small el-tag--info">' + SL.esc((row.extension || 'FILE').slice(1).toUpperCase()) + '</span>';
          }
        },
        { label: '原文件名', key: 'originalName' },
        {
          label: '分类',
          align: 'center',
          width: '90px',
          render: function (row) { return SL.esc(CATEGORY_LABEL[row.category] || row.category); }
        },
        { label: '大小', key: 'fileSizeLabel', align: 'right', width: '90px' },
        { label: '上传人', key: 'ownerName', align: 'center', width: '100px' },
        { label: '上传时间', key: 'uploadTime', align: 'center', width: '160px' },
        {
          label: '操作',
          align: 'center',
          width: '210px',
          render: function (row) {
            const prev = row.isImage
              ? '<button type="button" class="el-button el-button--small is-plain" data-preview="' + row.id + '">预览</button> '
              : '';
            return prev +
              '<a class="el-button el-button--small is-plain" href="' + SL.esc(ctx + row.downloadUrl) +
              '" download="' + SL.esc(row.originalName) + '">下载</a> ' +
              '<button type="button" class="el-button el-button--small el-button--danger is-plain" data-delete="' + row.id + '">删除</button>';
          }
        }
      ],
      rows: rows,
      emptyText: '暂无上传文件，可先在左侧上传'
    });
    tableEl.querySelectorAll('[data-preview]').forEach(function (el) {
      el.addEventListener('click', function () {
        const id = Number(el.getAttribute('data-preview'));
        const file = rows.find(function (r) { return Number(r.id) === id; });
        if (file && file.isImage) openPreview(file);
      });
    });
    tableEl.querySelectorAll('[data-delete]').forEach(function (el) {
      el.addEventListener('click', function () {
        const id = Number(el.getAttribute('data-delete'));
        const file = rows.find(function (r) { return Number(r.id) === id; });
        SL.confirmAction('确定删除文件「' + (file ? file.originalName : id) + '」吗？磁盘文件将同步清理。', async function () {
          await SL.api.fetch('/files/' + id, { method: 'DELETE' });
          SL.toast('文件及磁盘副本已删除', 'success');
          await load();
        });
      });
    });
  }

  async function load() {
    SL.setLoading(document.getElementById('files-page'), true);
    try {
      const data = await SL.api.get('/files', {
        category: qCategory.value,
        page: page,
        size: size
      });
      const rows = (data && data.list) || [];
      render(rows);
      SL.renderPagination(pagerEl, {
        page: data.page || 1,
        size: data.size || size,
        total: data.total || 0,
        onChange: function (next) {
          page = next.page;
          size = next.size;
          load();
        }
      });
    } catch (e) {
      /* 统一提示 */
    } finally {
      SL.setLoading(document.getElementById('files-page'), false);
    }
  }

  fileInput.addEventListener('change', function () {
    const raw = fileInput.files && fileInput.files[0];
    if (!raw) {
      nameEl.hidden = true;
      return;
    }
    nameEl.textContent = raw.name;
    nameEl.hidden = false;
  });
  categoryInput.addEventListener('change', function () {
    const rule = RULES[categoryInput.value] || RULES.attachment;
    fileInput.accept = rule.exts.join(',');
    fileInput.value = '';
    nameEl.hidden = true;
  });
  document.getElementById('btn-upload').addEventListener('click', upload);
  document.getElementById('btn-search').addEventListener('click', function () { page = 1; load(); });
  document.getElementById('btn-reset').addEventListener('click', function () {
    qCategory.value = '';
    page = 1;
    load();
  });
  headEl.textContent = isAdmin() ? '全部文件（管理员）' : '我的文件';
  load();
})();
