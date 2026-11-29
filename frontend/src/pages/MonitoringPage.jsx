import {useEffect, useState} from 'react'
import {Link} from 'react-router-dom'
import './MonitoringPage.css'

const LABELS = {cpu: 'CPU', memory: '메모리', disk: '디스크'}
const time = value => value ? new Date(value).toLocaleTimeString('ko-KR') : '기록 없음'
const percent = value => Number.isFinite(value) ? `${value.toFixed(1)}%` : '데이터 없음'

function MetricChart({metric, checkedAt, title}) {
    const end = new Date(checkedAt).getTime()
    const start = end - 60 * 60 * 1000
    const points = (metric?.points ?? []).filter(point =>
        Number.isFinite(point.value) && new Date(point.measuredAt).getTime() >= start &&
        new Date(point.measuredAt).getTime() <= end)
    // 수집이 끊긴 구간을 선으로 연결하지 않는다.
    const segments = []
    points.forEach(point => {
        const previous = segments.at(-1)?.at(-1)
        if (!previous || new Date(point.measuredAt) - new Date(previous.measuredAt) > 150000) {
            segments.push([])
        }
        segments.at(-1).push(point)
    })
    const x = measuredAt => 40 + (new Date(measuredAt).getTime() - start) / (end - start) * 540
    const y = value => 180 - Math.max(0, Math.min(100, value)) * 1.5

    return <svg className="monitor-chart" viewBox="0 0 600 215" role="img" aria-label={`${title} 최근 1시간 사용률 그래프`}>
        {[0, 50, 100].map(value => <g key={value}>
            <line x1="40" y1={y(value)} x2="580" y2={y(value)} stroke="#dfe7e4"/>
            <text x="4" y={y(value) + 4}>{value}%</text>
        </g>)}
        {segments.map((segment, index) => <g key={index}>
            <polyline fill="none" stroke="currentColor" strokeWidth="2.5"
                      points={segment.map(point => `${x(point.measuredAt)},${y(point.value)}`).join(' ')}/>
            {segment.map(point => <circle key={point.measuredAt} cx={x(point.measuredAt)} cy={y(point.value)} r="3" fill="currentColor">
                <title>{time(point.measuredAt)} · {percent(point.value)}</title>
            </circle>)}
        </g>)}
        {!points.length && <text x="300" y="105" textAnchor="middle">최근 1시간 데이터가 없습니다.</text>}
        <text x="40" y="207">{time(start)}</text>
        <text x="580" y="207" textAnchor="end">{time(end)}</text>
    </svg>
}

export default function MonitoringPage() {
    const [data, setData] = useState(null)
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
                setError('관리자 계정으로 로그인한 뒤 다시 열어 주세요.')
                setLoading(false)
                return
            }
            controller = new AbortController()
            setLoading(true)
            const timeout = setTimeout(() => controller.abort(), 90000)
            try {
                const response = await fetch('/api/admin/monitoring', {
                    headers: {Authorization: `Bearer ${token}`},
                    cache: 'no-store', signal: controller.signal,
                })
                if (!response.ok) throw new Error(
                    response.status === 401 ? '로그인이 만료됐습니다. 다시 로그인해 주세요.' :
                        response.status === 403 ? '관리자만 접근할 수 있습니다.' :
                            `모니터링 조회에 실패했습니다. (HTTP ${response.status})`)
                const result = await response.json()
                if (!disposed) {
                    setData(result)
                    setError('')
                }
            } catch (exception) {
                if (!disposed) setError(exception.name === 'AbortError'
                    ? '조회 시간이 초과됐습니다. 잠시 후 다시 시도합니다.' : exception.message)
            } finally {
                clearTimeout(timeout)
                if (!disposed) {
                    setLoading(false)
                    timer = setTimeout(load, 60000)
                }
            }
        }
        load()
        return () => {
            disposed = true
            clearTimeout(timer)
            controller?.abort()
        }
    }, [refreshKey])

    const selected = data?.servers.find(server => server.instanceId === selectedId) ?? data?.servers[0]

    return <main className="monitor-page">
        <header className="monitor-header">
            <div><Link to="/">← 홈페이지</Link><h1>서버 모니터링</h1>
                <p>마지막 조회 {time(data?.checkedAt)} · 60초마다 자동 갱신</p></div>
            <button disabled={loading} onClick={() => setRefreshKey(value => value + 1)}>
                {loading ? '조회 중…' : '새로고침'}
            </button>
        </header>
        <p className="monitor-note">서버 상태는 EC2 실행 상태입니다. 애플리케이션의 정상 응답 여부는 별도 확인이 필요합니다.</p>
        {error && <div className="monitor-error" role="alert">{error}{data && ' 표시된 값은 이전 조회 결과입니다.'}</div>}
        {!data && loading && <p role="status">서버 상태와 지표를 불러오고 있습니다.</p>}
        <section className="monitor-servers" aria-label="서버 선택">
            {data?.servers.map(server => <button key={server.instanceId}
                                                 className={`monitor-server ${selected?.instanceId === server.instanceId ? 'is-selected' : ''}`}
                                                 aria-pressed={selected?.instanceId === server.instanceId}
                                                 onClick={() => setSelectedId(server.instanceId)}>
                <strong>{server.name}</strong>
                <span className={server.instanceState === 'running' ? 'monitor-running' : 'monitor-stopped'}>
                    ● {server.instanceState}
                </span>
                <small>{server.instanceId}</small>
                <span>CPU {percent(server.cpu.latestValue)}</span>
            </button>)}
        </section>
        {selected && <section aria-label={`${selected.name} 상세 지표`}>
            <h2>{selected.name} 사용 현황</h2>
            <div className="monitor-metrics">
                {Object.entries(LABELS).map(([key, label]) => {
                    const metric = selected[key]
                    const value = metric.latestValue
                    return <article className="monitor-metric" key={key}>
                        <div className="monitor-metric-heading"><h3>{label}</h3>
                            <strong className={value >= 90 ? 'monitor-high' : ''}>{percent(value)}</strong></div>
                        <div className="monitor-meter"><div style={{width: `${Number.isFinite(value) ? Math.max(0, Math.min(100, value)) : 0}%`, background: value >= 90 ? '#d35442' : '#168269'}}/></div>
                        <p>마지막 측정 {time(metric.latestMeasuredAt)}</p>
                        {value == null && <p>최근 값이 없거나 서버가 실행 중이 아닙니다.</p>}
                        <MetricChart metric={metric} checkedAt={data.checkedAt} title={label}/>
                    </article>
                })}
            </div>
        </section>}
        <p className="monitor-note">그래프 점에 마우스를 올리면 측정 시간과 값을 볼 수 있습니다. 새로고침해도 서버의 60초 캐시가 반환될 수 있습니다.</p>
    </main>
}
