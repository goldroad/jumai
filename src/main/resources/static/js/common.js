// 公共 API 调用工具
const API = {
    get: (url) => {
        return fetch(url, {
            headers: {
                'satoken': localStorage.getItem('satoken') || ''
            }
        }).then(res => {
            if (res.status === 401) {
                handle401Error();
                throw new Error('未登录或登录已过期');
            }
            return res.json();
        });
    },
    post: (url, data) => {
        return fetch(url, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'satoken': localStorage.getItem('satoken') || ''
            },
            body: JSON.stringify(data)
        }).then(res => {
            if (res.status === 401) {
                handle401Error();
                throw new Error('未登录或登录已过期');
            }
            return res.text();
        });
    },
    postForm: (url, params) => {
        const formData = new URLSearchParams();
        for (const key in params) {
            formData.append(key, params[key]);
        }
        return fetch(url, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
                'satoken': localStorage.getItem('satoken') || ''
            },
            body: formData
        }).then(res => {
            if (res.status === 401) {
                handle401Error();
                throw new Error('未登录或登录已过期');
            }
            return res.text();
        });
    },
    delete: (url) => {
        return fetch(url, {
            method: 'DELETE',
            headers: {
                'satoken': localStorage.getItem('satoken') || ''
            }
        }).then(res => {
            if (res.status === 401) {
                handle401Error();
                throw new Error('未登录或登录已过期');
            }
            return res.text();
        });
    },
    put: (url, data) => {
        return fetch(url, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                'satoken': localStorage.getItem('satoken') || ''
            },
            body: JSON.stringify(data)
        }).then(res => {
            if (res.status === 401) {
                handle401Error();
                throw new Error('未登录或登录已过期');
            }
            return res.text();
        });
    }
};

// 按 ID 查询单个演出（后端按主键直接查一条，不再遍历列表分页）
async function findTicketById(rawId) {
    const target = Number(rawId);
    if (!Number.isInteger(target) || target <= 0) return null;

    const ticket = await API.get('/api/ticket/detail/' + target);
    if (!ticket || ticket.id === undefined || ticket.id === null) return null;
    return ticket;
}

// 处理401错误
function handle401Error() {
    localStorage.removeItem('satoken');
    localStorage.removeItem('username');
    localStorage.removeItem('role');
    localStorage.removeItem('userId');
    alert('登录已过期，请重新登录');
    location.href = '/login.html';
}

// 用户信息处理
const Auth = {
    isLoggedIn: () => !!localStorage.getItem('satoken'),
    logout: () => {
        API.post('/api/user/logout').then(() => {
            localStorage.removeItem('satoken');
            localStorage.removeItem('username');
            localStorage.removeItem('role');
            localStorage.removeItem('userId');
            location.href = '/login.html';
        });
    },
    checkRole: (role) => {
        const userRole = localStorage.getItem('role');
        const token = localStorage.getItem('satoken');
        if (!token || userRole !== role) {
            alert('登录已过期或无权访问');
            localStorage.removeItem('satoken');
            localStorage.removeItem('username');
            localStorage.removeItem('role');
            localStorage.removeItem('userId');
            location.href = '/login.html';
        }
    }
};

// 页面加载时动态渲染导航栏
const renderNavbar = () => {
    const navContainer = document.getElementById('nav-container');
    if (navContainer) {
        const username = localStorage.getItem('username');
        const role = localStorage.getItem('role');
        const isLoggedIn = Auth.isLoggedIn();

        navContainer.innerHTML = `
            <nav class="navbar navbar-expand-lg navbar-dark bg-gradient bg-primary shadow-md py-3">
                <div class="container">
                    <a class="navbar-brand d-flex align-items-center" href="/index.html">
                        <svg xmlns="http://www.w3.org/2000/svg" width="32" height="32" fill="currentColor" class="bi bi-ticket-perforated me-2" viewBox="0 0 16 16">
                            <path d="M0 4.5A1.5 1.5 0 0 1 1.5 3h13A1.5 1.5 0 0 1 16 4.5V6a.5.5 0 0 1-.5.5 1.5 1.5 0 0 0 0 3 .5.5 0 0 1 .5.5v1.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 0 11.5V10a.5.5 0 0 1 .5-.5 1.5 1.5 0 1 0 0-3A.5.5 0 0 1 0 6V4.5ZM1.5 4a.5.5 0 0 0-.5.5v1.05a2.5 2.5 0 0 1 0 4.9v1.05a.5.5 0 0 0 .5.5h13a.5.5 0 0 0 .5-.5v-1.05a2.5 2.5 0 0 1 0-4.9V4.5a.5.5 0 0 0-.5-.5h-13ZM2 10a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v.5a.5.5 0 0 1-.5.5h-11a.5.5 0 0 1-.5-.5V10Zm0-4a1 1 0 0 0-1 1v.5a.5.5 0 0 1-.5.5h11a.5.5 0 0 1 .5-.5V7a1 1 0 0 0-1-1H2Z"/>
                        </svg>
                        <div>
                            <div class="fw-bold text-xl">巨麦票务</div>
                            <div class="text-xs opacity-80">专业演出票务平台</div>
                        </div>
                    </a>
                    <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#navbarNav">
                        <span class="navbar-toggler-icon"></span>
                    </button>
                    <div class="collapse navbar-collapse" id="navbarNav">
                        <ul class="navbar-nav me-auto gap-4">
                            <li class="nav-item"><a class="nav-link fw-medium hover:text-white" href="/index.html">首页</a></li>
                            <li class="nav-item dropdown">
                                <a class="nav-link dropdown-toggle fw-medium" href="#" role="button" data-bs-toggle="dropdown">演出分类</a>
                                <ul class="dropdown-menu" id="category-dropdown">
                                    <li><a class="dropdown-item" href="/index.html?category=">全部演出</a></li>
                                </ul>
                            </li>
                            <li class="nav-item"><a class="nav-link fw-medium" href="/seckill.html">秒杀专区</a></li>
                            <li class="nav-item"><a class="nav-link fw-medium" href="/verify-code.html">验证码查看</a></li>
                            <li class="nav-item"><a class="nav-link fw-medium" href="/challenge.html">挑战目标</a></li>
                        </ul>
                        <div class="d-flex align-items-center gap-3">
                            ${isLoggedIn ? `
                                <div class="dropdown">
                                    <button class="btn btn-outline-light rounded-full px-4 py-2 dropdown-toggle" type="button" data-bs-toggle="dropdown">
                                        <span class="fw-bold">${username}</span>
                                    </button>
                                    <ul class="dropdown-menu dropdown-menu-end">
                                        <li><a class="dropdown-item" href="${role === 'admin' ? '/admin/dashboard.html' : '/user/dashboard.html'}">${role === 'admin' ? '后台管理' : '个人中心'}</a></li>
                                        <li><hr class="dropdown-divider"></li>
                                        <li><a class="dropdown-item" href="#" onclick="Auth.logout()">退出登录</a></li>
                                    </ul>
                                </div>
                            ` : `
                                <a class="btn btn-outline-light rounded-full px-4 py-2" href="/login.html">登录</a>
                                <a class="btn btn-light text-primary rounded-full px-4 py-2 fw-bold" href="/register.html">注册</a>
                            `}
                        </div>
                    </div>
                </div>
            </nav>
        `;
    }
};

// 动态渲染页脚（确保在页面内容加载完成后执行）
const renderFooter = () => {
    let footer = document.getElementById('common-footer');
    if (!footer) {
        footer = document.createElement('footer');
        footer.id = 'common-footer';
        // 使用 Bootstrap 间距类：顶部留白 48px，避免页脚标题紧贴边缘
        footer.className = 'bg-dark text-white pt-5 pb-4 mt-5 mt-auto';
        footer.innerHTML = `
            <div class="container">
                <div class="row">
                    <div class="col-md-4 mb-6">
                        <div class="d-flex align-items-center mb-4">
                            <svg xmlns="http://www.w3.org/2000/svg" width="32" height="32" fill="currentColor" class="bi bi-ticket-perforated me-2" viewBox="0 0 16 16">
                                <path d="M0 4.5A1.5 1.5 0 0 1 1.5 3h13A1.5 1.5 0 0 1 16 4.5V6a.5.5 0 0 1-.5.5 1.5 1.5 0 0 0 0 3 .5.5 0 0 1 .5.5v1.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 0 11.5V10a.5.5 0 0 1 .5-.5 1.5 1.5 0 1 0 0-3A.5.5 0 0 1 0 6V4.5ZM1.5 4a.5.5 0 0 0-.5.5v1.05a2.5 2.5 0 0 1 0 4.9v1.05a.5.5 0 0 0 .5.5h13a.5.5 0 0 0 .5-.5v-1.05a2.5 2.5 0 0 1 0-4.9V4.5a.5.5 0 0 0-.5-.5h-13ZM2 10a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v.5a.5.5 0 0 1-.5.5h-11a.5.5 0 0 1-.5-.5V10Zm0-4a1 1 0 0 0-1 1v.5a.5.5 0 0 1-.5.5h11a.5.5 0 0 1 .5-.5V7a1 1 0 0 0-1-1H2Z"/>
                            </svg>
                            <div>
                                <div class="fw-bold text-xl">巨麦票务</div>
                                <div class="text-xs opacity-80">专业演出票务平台</div>
                            </div>
                        </div>
                        <p class="text-gray-400 mb-4">巨麦票务是国内领先的演出票务平台，为您提供演唱会、体育赛事、话剧、相声等各类演出门票预订服务。</p>
                        <div class="flex space-x-4">
                            <a href="#" class="text-gray-400 hover:text-white transition-colors">
                                <svg xmlns="http://www.w3.org/2000/svg" width="20" height="20" fill="currentColor" class="bi bi-wechat" viewBox="0 0 16 16">
                                    <path d="M11.176 14.429c-.206 0-.373-.167-.373-.373 0-.205.167-.372.373-.372.206 0 .373.167.373.372 0 .206-.167.373-.373.373Zm3.507-2.387c-.881 0-1.694.544-2.024 1.319-.081.179-.195.277-.333.277-.222 0-.364-.232-.277-.401.604-1.28 1.108-2.722 1.459-4.244.079-.356-.072-.728-.333-.919-.195-.138-.427-.188-.658-.115-1.012.356-2.317.533-3.737.533h-.036c-1.396 0-2.69-.172-3.675-.504-.222-.072-.454-.031-.633.106-.214.16-.346.417-.346.701 0 .703.571 1.274 1.274 1.274.691 0 1.267-.564 1.274-1.267 0-.115.081-.206.195-.206.106 0 .195.081.195.195 0 .427-.346.774-.774.774h-.029c-.766 0-1.443.519-1.665 1.267-.316 1.095-.564 2.269-.735 3.485-.106.798.277 1.554 1.019 1.833.784.294 1.628.222 2.394-.195.454-.262.881-.618 1.256-1.044.141.115.294.167.454.167.487 0 .888-.388.888-.865 0-.478-.388-.865-.865-.865-.15-.015-.294-.053-.427-.115.48-.454.833-.992 1.044-1.621.061.195.15.372.277.519.316.346.784.454 1.234.316.544-.179.946-.665.946-1.267 0-.665-.478-1.226-1.095-1.319-.356-.053-.712.053-1.0.316-.115.123-.247.289-.388.487.643-.045 1.234-.222 1.735-.504.435-.232.742-.564.892-1.012.138-.408.106-.873-.098-1.256-.247-.435-.643-.75-.1.115.511.833.808 1.808.808 2.817 0 .571.131 1.115.372 1.604.526.364 1.176.571 1.851.571Z"/>
                                </svg>
                            </a>
                            <a href="#" class="text-gray-400 hover:text-white transition-colors">
                                <svg xmlns="http://www.w3.org/2000/svg" width="20" height="20" fill="currentColor" class="bi bi-weibo" viewBox="0 0 16 16">
                                    <path d="M12.915 2.566a2.46 2.46 0 0 0-1.74-1.741C9.703.632 8.83 0 8 0S6.296.632 5.825.825A2.46 2.46 0 0 0 4.085 2.566C3.5 3.617 3.25 4.8 3.25 6.075c0 4.725 3.825 8.55 8.55 8.55 1.275 0 2.46-.25 3.511-.825a2.46 2.46 0 0 0 1.741-1.741c.193-.471.825-1.344.825-2.215-.001-4.725-3.826-8.55-8.551-8.55Zm-5.025 10.779c-2.133 0-3.85-1.716-3.85-3.85 0-2.133 1.717-3.85 3.85-3.85 2.134 0 3.85 1.717 3.85 3.85 0 2.134-1.716 3.85-3.85 3.85Zm5.7-6.309c-2.133 0-3.85-1.716-3.85-3.85 0-2.133 1.717-3.85 3.85-3.85 2.134 0 3.85 1.717 3.85 3.85 0 2.134-1.716 3.85-3.85 3.85Z"/>
                                </svg>
                            </a>
                            <a href="#" class="text-gray-400 hover:text-white transition-colors">
                                <svg xmlns="http://www.w3.org/2000/svg" width="20" height="20" fill="currentColor" class="bi bi-instagram" viewBox="0 0 16 16">
                                    <path d="M8 0C5.829 0 5.556.01 4.703.048 3.85.088 3.269.222 2.76.42a3.917 3.917 0 0 0-1.417.923A3.927 3.927 0 0 0 .42 2.76C.222 3.268.087 3.85.048 4.7.01 5.555 0 5.827 0 8.001c0 2.172.01 2.444.048 3.297.04.852.174 1.433.372 1.942.205.526.478.972.923 1.417.444.445.89.719 1.416.923.51.198 1.09.333 1.942.372C5.555 15.99 5.827 16 8 16s2.444-.01 3.298-.048c.851-.04 1.434-.174 1.943-.372a3.916 3.916 0 0 0 1.416-.923c.445-.445.718-.891.923-1.417.197-.509.332-1.09.372-1.942C15.99 10.445 16 10.173 16 8s-.01-2.445-.048-3.299c-.04-.851-.175-1.433-.372-1.941a3.926 3.926 0 0 0-.923-1.417A3.911 3.911 0 0 0 13.24.42c-.51-.198-1.092-.333-1.943-.372C10.443.01 10.172 0 7.998 0h.003zm-.717 1.442h.718c2.136 0 2.389.007 3.232.046.78.035 1.204.166 1.486.275.373.145.64.319.92.599.28.28.453.546.598.92.11.281.24.705.275 1.485.039.843.047 1.096.047 3.231s-.008 2.389-.047 3.232c-.035.78-.166 1.203-.275 1.485a2.47 2.47 0 0 1-.599.919c-.28.28-.546.453-.92.598-.28.11-.704.24-1.485.276-.843.038-1.096.047-3.232.047s-2.39-.009-3.233-.047c-.78-.036-1.203-.166-1.485-.276a2.478 2.478 0 0 1-.92-.598 2.48 2.48 0 0 1-.6-.92c-.109-.281-.24-.705-.275-1.485-.038-.843-.046-1.096-.046-3.233 0-2.136.008-2.388.046-3.231.036-.78.166-1.204.276-1.486.145-.373.319-.64.599-.92.28-.28.546-.453.92-.598.282-.11.705-.24 1.485-.276.738-.034 1.024-.044 2.515-.045v.002zm4.988 1.328a.96.96 0 1 0 0 1.92.96.96 0 0 0 0-1.92zm-4.27 1.122a4.109 4.109 0 1 0 0 8.217 4.109 4.109 0 0 0 0-8.217zm0 1.441a2.667 2.667 0 1 1 0 5.334 2.667 2.667 0 0 1 0-5.334z"/>
                                </svg>
                            </a>
                        </div>
                    </div>
                    <div class="col-md-2 mb-6">
                        <h5 class="text-lg font-semibold mb-4">关于我们</h5>
                        <ul class="space-y-2">
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">公司简介</a></li>
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">联系方式</a></li>
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">加入我们</a></li>
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">媒体报道</a></li>
                        </ul>
                    </div>
                    <div class="col-md-2 mb-6">
                        <h5 class="text-lg font-semibold mb-4">帮助中心</h5>
                        <ul class="space-y-2">
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">购票指南</a></li>
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">常见问题</a></li>
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">退票政策</a></li>
                            <li><a href="#" class="text-gray-400 hover:text-white transition-colors">隐私政策</a></li>
                        </ul>
                    </div>
                    <div class="col-md-4 mb-6">
                        <h5 class="text-lg font-semibold mb-4">联系我们</h5>
                        <ul class="space-y-3">
                            <li class="flex items-start">
                                <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" fill="currentColor" class="bi bi-geo-alt me-3 mt-0.5" viewBox="0 0 16 16">
                                    <path d="M12.166 8.94c-.524 1.062-1.234 2.12-1.96 3.07A31.493 31.493 0 0 1 8 14.58a31.481 31.481 0 0 1-2.206-2.57c-.726-.95-1.436-2.008-1.96-3.07C3.304 7.867 3 6.862 3 6a5 5 0 0 1 10 0c0 .862-.305 1.867-.834 2.94zM8 16s6-5.686 6-10A6 6 0 0 0 2 6c0 4.314 6 10 6 10z"/>
                                    <path d="M8 8a2 2 0 1 1 0-4 2 2 0 0 1 0 4zm0 1a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"/>
                                </svg>
                                <span class="text-gray-400">北京市朝阳区建国路88号巨麦大厦</span>
                            </li>
                            <li class="flex items-center">
                                <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" fill="currentColor" class="bi bi-phone me-3" viewBox="0 0 16 16">
                                    <path d="M13.601 2.326A7.854 7.854 0 0 0 7.994 0C3.627 0 .068 3.558.064 7.926c0 1.399.366 2.76 1.057 3.965L0 16l4.204-1.102a7.933 7.933 0 0 0 3.79.965h.004c4.368 0 7.926-3.558 7.93-7.93A7.898 7.898 0 0 0 13.6 2.326zM7.994 14.521a6.573 6.573 0 0 1-3.356-.92l-.24-.144-2.494.654.666-2.433-.156-.251a6.56 6.56 0 0 1-1.007-3.505c0-3.626 2.957-6.584 6.591-6.584a6.56 6.56 0 0 1 4.66 1.931 6.557 6.557 0 0 1 1.928 4.66c-.004 3.639-2.961 6.592-6.592 6.592zm3.615-4.934c-.197-.099-1.17-.578-1.353-.646-.182-.065-.315-.099-.445.099-.133.197-.513.646-.627.775-.114.133-.232.148-.43.05-.197-.1-.836-.308-1.592-.985-.59-.525-.985-1.175-1.103-1.372-.114-.198-.011-.304.088-.403.087-.088.197-.232.296-.346.1-.114.133-.198.198-.33.065-.134.034-.248-.015-.347-.05-.099-.445-1.076-.612-1.47-.16-.389-.323-.335-.445-.34-.114-.007-.247-.007-.38-.007a.729.729 0 0 0-.529.247c-.182.198-.691.677-.691 1.654 0 .977.71 1.916.81 2.049.098.133 1.394 2.132 3.383 2.992.47.205.84.326 1.129.418.475.152.904.129 1.246.08.38-.058 1.171-.48 1.338-.943.164-.464.164-.86.114-.943-.049-.084-.182-.133-.38-.232z"/>
                                </svg>
                                <span class="text-gray-400">400-123-4567</span>
                            </li>
                            <li class="flex items-center">
                                <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" fill="currentColor" class="bi bi-envelope me-3" viewBox="0 0 16 16">
                                    <path d="M0 4a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H2a2 2 0 0 1-2-2V4zm2-1a1 1 0 0 0-1 1v.217l7 4.2 7-4.2V4a1 1 0 0 0-1-1H2zm13 2.383-4.708 2.825L15 11.105V5.383zm-.034 6.876-5.64-3.471L8 9.583l-1.326-.795-5.64 3.47A1 1 0 0 0 2 13h12a1 1 0 0 0 .966-.741zM1 11.105l4.708-2.897L1 5.383v5.722z"/>
                                </svg>
                                <span class="text-gray-400">support@jumai.com</span>
                            </li>
                        </ul>
                    </div>
                </div>
                <div class="border-t border-gray-700 mt-8 pt-6 text-center text-gray-500 text-sm">
                    <p>© 2026 巨麦票务 版权所有 | 京ICP备12345678号
                       <a href="/api/system/init-db"
                          class="text-gray-500 hover:text-white transition-colors ms-4"
                          title="重置数据库为靶场初始状态（DROP + 建表 + 5 万条示例数据）">🔧 初始化数据库</a>
                       <a href="https://github.com/goldroad/jumai" target="_blank" rel="noopener noreferrer"
                          class="text-gray-500 hover:text-white transition-colors ms-4"
                          title="从 GitHub 下载靶场最新代码">⬇️ 下载靶场最新代码</a>
                    </p>
                </div>
            </div>
        `;
    }
    document.body.appendChild(footer);
};

let __authValidated = false;
function validateStoredLogin() {
    if (__authValidated) return;
    if (!Auth.isLoggedIn()) return;
    __authValidated = true;
    const userId = localStorage.getItem('userId');
    if (!userId) return;
    API.get(`/api/user/${userId}`).then(user => {
        if (!user) return;
        const newUsername = user.username || localStorage.getItem('username') || '';
        const newRole = user.role || localStorage.getItem('role') || '';
        const oldUsername = localStorage.getItem('username') || '';
        const oldRole = localStorage.getItem('role') || '';
        localStorage.setItem('username', newUsername);
        localStorage.setItem('role', newRole);
        if (oldUsername !== newUsername || oldRole !== newRole) {
            renderNavbar();
        }
    }).catch(() => {});
}

// 立即执行导航栏渲染（假设脚本在 nav-container 之后引入）
renderNavbar();
validateStoredLogin();
loadCategories();

// 加载演出分类
function loadCategories() {
    API.get('/api/ticket/categories').then(categories => {
        const dropdown = document.getElementById('category-dropdown');
        if (!dropdown || !categories || !Array.isArray(categories)) return;

        const allItem = dropdown.querySelector('li');
        categories.forEach(category => {
            const li = document.createElement('li');
            li.innerHTML = `<a class="dropdown-item" href="/index.html?category=${encodeURIComponent(category)}">${category}</a>`;
            dropdown.appendChild(li);
        });
    });
}

// 设置页面布局为flexbox，使页脚贴底 + 内容与页脚保持间隙
const setupPageLayout = () => {
    document.documentElement.style.minHeight = '100%';
    document.body.style.minHeight = '100vh';
    document.body.style.display = 'flex';
    document.body.style.flexDirection = 'column';
    // 给 body 整体左右留出边距，避免内容贴浏览器边缘
    document.body.style.margin = '0';
};

// 页脚渲染只在 DOMContentLoaded 事件中执行
document.addEventListener('DOMContentLoaded', () => {
    setupPageLayout();
    renderFooter();
});
