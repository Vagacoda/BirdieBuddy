import {useEffect, useState} from 'react'
import {Link} from 'react-router-dom'
import serverIcon from '../assets/server-icon.png'
import './MonitoringPage.css'

const LABELS = {cpu: 'CPU', memory: '메모리', disk: '디스크'}
const time = value => value == null ? '기록 없음' : new Date(value).toLocaleTimeString('ko-KR', {hour12: false})
const shortTime = value => new Date(value).toLocaleTimeString('ko-KR', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
})
const percent = value => Number.isFinite(value) ? `${value.toFixed(1)}%` : '—'
const status = server => {
    if (server.instanceState !== 'running') return {
        kind: 'offline',
        label: server.instanceState === 'stopped' ? '중지됨' : server.instanceState
    }
    if (['cpu', 'memory', 'disk'].some(key => server[key].latestValue >= 90)) return {kind: 'warning', label: '사용률 경고'}
    if (['cpu', 'memory', 'disk'].some(key => server[key].latestValue == null)) return {
        kind: 'unknown',
        label: '지표 확인 필요'
    }
    return {kind: 'running', label: '실행 중'}
}

function MetricChart({metric, checkedAt, title}) {
    const end = new Date(checkedAt).getTime()
    const start = end - 3600000
    const points = (metric?.points ?? []).filter(point => Number.isFinite(point.value) &&
        new Date(point.measuredAt).getTime() >= start && new Date(point.measuredAt).getTime() <= end)
        .slice().sort((a, b) => new Date(a.measuredAt) - new Date(b.measuredAt))
    const segments = []
    points.forEach(point => {
        const previous = segments.at(-1)?.at(-1)
        if (!previous || new Date(point.measuredAt) - new Date(previous.measuredAt) > 150000) segments.push([])
        segments.at(-1).push(point)
    })
    const x = date => 52 + (new Date(date).getTime() - start) / 3600000 * 916
    const y = value => 190 - Math.min(100, Math.max(0, value)) * 1.7
    return <div className="mon-chart-scroll">
        <svg className="mon-chart" viewBox="0 0 1000 230" role="img" aria-label={`${title} 최근 1시간, 1분 평균 사용률`}>
            <rect x="52" y="20" width="916" height="17" fill="#fff2ec"/>
            {[0, 25, 50, 75, 100].map(value => <g key={value}>
                <line x1="52" y1={y(value)} x2="968" y2={y(value)} stroke="#e4e9ef"/>
                <text x="40" y={y(value) + 4} textAnchor="end">{value}%</text>
            </g>)}
            <line x1="52" y1={y(90)} x2="968" y2={y(90)} stroke="#dc755b" strokeDasharray="5 5"/>
            <text x="966" y={y(90) - 5} textAnchor="end" className="mon-threshold-label">경고 90%</text>
            {[0, 15, 30, 45, 60].map(minutes => <g key={minutes}>
                <line x1={x(start + minutes * 60000)} x2={x(start + minutes * 60000)} y1="20" y2="190"
                      stroke="#eef1f5"/>
                <text x={x(start + minutes * 60000)} y="218"
                      textAnchor="middle">{shortTime(start + minutes * 60000)}</text>
            </g>)}
            {segments.map((segment, i) => <g key={i}>
                <polyline fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinejoin="round"
                          points={segment.map(point => `${x(point.measuredAt)},${y(point.value)}`).join(' ')}/>
                {segment.map(point => <circle key={point.measuredAt} cx={x(point.measuredAt)} cy={y(point.value)} r="3"
                                              fill="currentColor">
                    <title>{time(point.measuredAt)} · {percent(point.value)}</title>
                </circle>)}
            </g>)}
            {!points.length && <text x="510" y="115" textAnchor="middle">최근 1시간 측정 기록 없음</text>}
        </svg>
    </div>
}

function Topology({servers, selectedId, onSelect}) {
    const positions = {DB: 'db', 'WAS-A': 'was-a', 'WAS-B': 'was-b', WEB: 'web'}
    return <div className="mon-topology-scroll">
        <div className="mon-topology">
            <svg viewBox="0 0 1000 300" preserveAspectRatio="none" className="mon-connections" aria-hidden="true">
                <path d="M150 150 L500 66 L850 150 M150 150 L500 234 L850 150"/>
            </svg>
            {servers.map(server => {
                const state = status(server)
                return <button key={server.instanceId}
                               className={`mon-node mon-node-${positions[server.name] ?? 'web'} ${state.kind} ${selectedId === server.instanceId ? 'selected' : ''}`}
                               aria-pressed={selectedId === server.instanceId}
                               onClick={() => onSelect(server.instanceId)}>
                    <span className="mon-node-icon"><img src={serverIcon} alt=""/><span
                        className="mon-status-dot"/></span>
                    <strong>{server.name}</strong><span className="mon-node-state">{state.label}</span>
                    <span
                        className="mon-node-values">CPU {percent(server.cpu.latestValue)} · MEM {percent(server.memory.latestValue)}</span>
                </button>
            })}
        </div>
    </div>
}

function EventTimeline({events, servers, checkedAt, error}) {
    const [selectedEventId, setSelectedEventId] = useState(null)
    const selected = events.find(event => event.id === selectedEventId) ?? events[0]
    const end = new Date(checkedAt).getTime()
    const start = end - 86400000
    return <section className="mon-panel mon-events">
        <div className="mon-section-heading">
            <div><h2>이벤트 타임라인</h2><p>최근 24시간 · 최대 200건 · 점을 선택하면 상세 표시</p></div>
            <div className="mon-legend"><span><i className="warning"/>경고</span><span><i className="running"/>회복</span>
            </div>
        </div>
        {error && <p role="alert" className="mon-event-error">{error} 기존 기록이 있으면 이전 조회 결과입니다.</p>}
        <div className="mon-event-layout">
            <div className="mon-event-plot">
                {servers.map(server => <div className="mon-event-lane" key={server.instanceId}>
                    <span className="mon-lane-label">{server.name}</span>
                    <div className="mon-event-track">
                        {events.filter(event => event.instanceId === server.instanceId).map(event => {
                            const left = Math.max(0, Math.min(100, (new Date(event.occurredAt).getTime() - start) / 86400000 * 100))
                            const label = `${event.serverName} ${LABELS[event.metricName] ?? event.metricName} ${event.eventType === 'WARNING' ? '경고' : '회복'} ${percent(event.measuredValue)} · ${time(event.occurredAt)}`
                            return <button key={event.id}
                                           className={`mon-event-dot ${event.eventType === 'WARNING' ? 'warning' : 'running'} ${selected?.id === event.id ? 'selected' : ''}`}
                                           style={{left: `${left}%`}} title={label} aria-label={label}
                                           onMouseEnter={() => setSelectedEventId(event.id)}
                                           onFocus={() => setSelectedEventId(event.id)}
                                           onClick={() => setSelectedEventId(event.id)}/>
                        })}
                    </div>
                </div>)}
                <div className="mon-event-times"><span>24시간 전</span><span>12시간 전</span><span>현재</span></div>
                {!events.length && !error && <p className="mon-empty-events">기록된 사용률 경고·회복 이벤트가 없습니다.</p>}
            </div>
            <aside className="mon-event-detail">
                {selected ? <><span
                        className={`mon-badge ${selected.eventType === 'WARNING' ? 'warning' : 'running'}`}>{selected.eventType === 'WARNING' ? '사용률 경고' : '사용률 회복'}</span>
                        <h3>{selected.serverName} · {LABELS[selected.metricName] ?? selected.metricName}</h3>
                        <strong>{percent(selected.measuredValue)}</strong>
                        <p>{new Date(selected.occurredAt).toLocaleString('ko-KR')}</p>
                        <p>{selected.eventType === 'WARNING' ? '1분 평균이 90% 이상으로 진입했습니다.' : '1분 평균이 85% 미만으로 내려왔습니다.'}</p></>
                    : <><h3>이벤트 상세</h3><p>타임라인의 점을 선택하면 서버와 측정값을 확인할 수 있습니다.</p></>}
            </aside>
        </div>
        {!!events.length && <details className="mon-event-list">
            <summary>이벤트 목록 {events.length}건</summary>
            <div className="mon-table-scroll">
                <table>
                    <thead>
                    <tr>
                        <th>측정 시각</th>
                        <th>서버</th>
                        <th>지표</th>
                        <th>구분</th>
                        <th>사용률</th>
                    </tr>
                    </thead>
                    <tbody>{events.map(event => <tr key={event.id}>
                        <td>{new Date(event.occurredAt).toLocaleString('ko-KR')}</td>
                        <td>{event.serverName}</td>
                        <td>{LABELS[event.metricName] ?? event.metricName}</td>
                        <td>{event.eventType === 'WARNING' ? '경고' : '회복'}</td>
                        <td>{percent(event.measuredValue)}</td>
                    </tr>)}</tbody>
                </table>
            </div>
        </details>}
    </section>
}

export default function MonitoringPage() {
    const [data, setData] = useState(null)
    const [events, setEvents] = useState([])
    const [eventError, setEventError] = useState('')
    const [selectedId, setSelectedId] = useState(null)
    const [error, setError] = useState('')
    const [loading, setLoading] = useState(true)
    const [refreshKey, setRefreshKey] = useState(0)

    useEffect(() => {
        let disposed = false
        let timer
        let controller

        async function load() {
            const token = sessionStorage.getItem('birdiebuddy.accessToken')
            if (!token) {
                setError('관리자 계정으로 로그인해 주세요.');
                setLoading(false);
                return
            }
            controller = new AbortController()
            setLoading(true)
            const timeout = setTimeout(() => controller.abort(), 90000)
            const options = {headers: {Authorization: `Bearer ${token}`}, cache: 'no-store', signal: controller.signal}
            try {
                const [metricsResult, eventsResult] = await Promise.allSettled([
                    fetch('/api/admin/monitoring', options).then(async response => {
                        if (!response.ok) throw new Error(response.status === 403 ? '관리자만 접근할 수 있습니다.' :
                            response.status === 401 ? '다시 로그인해 주세요.' : `서버 지표 조회 실패 (HTTP ${response.status})`)
                        return response.json()
                    }),
                    fetch('/api/admin/monitoring/events', options).then(async response => {
                        if (!response.ok) throw new Error(response.status === 404 ? '이벤트 수집 백엔드를 먼저 적용해 주세요.' : `이벤트 조회 실패 (HTTP ${response.status})`)
                        return response.json()
                    }),
                ])
                if (disposed) return
                if (metricsResult.status === 'fulfilled') {
                    setData(metricsResult.value);
                    setError('')
                } else setError(metricsResult.reason.name === 'AbortError' ? '서버 지표 조회 시간이 초과됐습니다.' : metricsResult.reason.message)
                if (eventsResult.status === 'fulfilled') {
                    setEvents(eventsResult.value);
                    setEventError('')
                } else setEventError(eventsResult.reason.name === 'AbortError' ? '이벤트 조회 시간이 초과됐습니다.' : eventsResult.reason.message)
            } finally {
                clearTimeout(timeout)
                if (!disposed) {
                    setLoading(false);
                    timer = setTimeout(load, 60000)
                }
            }
        }

        load()
        return () => {
            disposed = true;
            clearTimeout(timer);
            controller?.abort()
        }
    }, [refreshKey])

    const selected = data?.servers.find(server => server.instanceId === selectedId) ?? data?.servers[0]
    return <main className="mon-page">
        <header className="mon-header">
            <div><Link to="/">← BirdieBuddy</Link><h1>서버 모니터링</h1>
                <p>인프라 현황과 사용률 이벤트를 한곳에서 확인합니다.</p></div>
            <div className="mon-refresh"><span>마지막 조회 {time(data?.checkedAt)}</span>
                <button disabled={loading}
                        onClick={() => setRefreshKey(value => value + 1)}>{loading ? '조회 중…' : '새로고침'}</button>
            </div>
        </header>
        {error && <div className="mon-error" role="alert">{error}{data && ' 현재 화면은 이전 조회 결과입니다.'}</div>}
        {!data && loading && <div className="mon-panel" role="status">서버 정보를 불러오고 있습니다.</div>}
        {data && <>
            <EventTimeline events={events} servers={data.servers} checkedAt={data.checkedAt} error={eventError}/>
            <section className="mon-panel">
                <div className="mon-section-heading">
                    <div><h2>서버 연결도</h2><p>아이콘을 선택하면 아래에서 해당 서버의 사용률을 볼 수 있습니다.</p></div>
                    <div className="mon-legend"><span><i className="running"/>실행 중</span><span><i className="warning"/>90% 이상</span><span><i
                        className="offline"/>중지</span><span><i className="unknown"/>확인 필요</span></div>
                </div>
                <Topology servers={data.servers} selectedId={selected?.instanceId} onSelect={setSelectedId}/>
                <p className="mon-footnote">EC2 실행 상태와 최신 사용률 기준입니다. 연결선은 서버 구성을 나타내며, 통신 성공이나 애플리케이션 정상 여부를 보장하지
                    않습니다.</p>
            </section>
            {selected && <section className="mon-details">
                <div className="mon-section-heading">
                    <div><h2>{selected.name} 사용 현황</h2><p>{selected.instanceId} · 최근 1시간 · 1분 평균</p></div>
                    <span className={`mon-badge ${status(selected).kind}`}>{status(selected).label}</span></div>
                {Object.entries(LABELS).map(([key, label]) => {
                    const metric = selected[key]
                    const value = metric.latestValue
                    return <article className={`mon-panel mon-metric mon-metric-${key}`} key={key}>
                        <div className="mon-metric-heading"><h3>{label}</h3><strong>{percent(value)}</strong>
                            <div className="mon-meter" role="img" aria-label={`${label} 사용률 ${percent(value)}`}><span
                                style={{
                                    width: `${Number.isFinite(value) ? Math.max(0, Math.min(100, value)) : 0}%`,
                                    background: value >= 90 ? '#da6a40' : undefined
                                }}/></div>
                            <span className="mon-measured">측정 {time(metric.latestMeasuredAt)}</span></div>
                        {value == null && <p className="mon-footnote">최신 값이 없습니다. 중지된 서버이거나 최근 수집값이 없는 상태입니다.</p>}
                        <MetricChart metric={metric} checkedAt={data.checkedAt} title={label}/>
                    </article>
                })}
            </section>}
        </>}
        <footer className="mon-footnote">60초마다 자동 갱신 · 경고: 90% 이상 진입 · 회복: 85% 미만 · 그래프 점에 마우스를 올리면 측정값 표시</footer>
    </main>
}
