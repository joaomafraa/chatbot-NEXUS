import React, { useCallback, useEffect, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { motion, useReducedMotion, useScroll, useSpring, useTransform } from 'framer-motion';
import './style.css';
import FoldText from './FoldText';
import GradientASCII from './GradientASCII';
import JornadaAtendimento from './JornadaAtendimento';
import Magnet from './Magnet';
import NexusCircularCarousel from './NexusCircularCarousel';
import Orb from './Orb';

const curvaEntrada = [.23, 1, .32, 1];
const tituloAbertura = 'Uma conversa começa.\nO atendimento continua.';
const esperaPelasFitas = 3000;
const destaqueDasFitas = 360;

function Flow({ progress, onFirstFrame, onUnavailable }) {
  const video = useRef(null);
  const enquadramento = useSpring(progress, { stiffness: 110, damping: 26, mass: .55 });
  const quadros = [0, .10, .50, .80];
  const x = useTransform(enquadramento, quadros, ['0%', '0%', '-7%', '-11%']);
  const y = useTransform(enquadramento, quadros, ['0%', '0%', '8%', '2%']);
  const rotate = useTransform(enquadramento, quadros, [0, 0, 15, 19]);
  const scale = useTransform(enquadramento, quadros, [1, 1, 1.38, 1.48]);
  const opacity = useTransform(enquadramento, [.53, .74, .95], [1, .68, 0]);
  const sombra = useTransform(enquadramento, [.14, .48], [1, .22]);
  const luz = useTransform(enquadramento, [0, .34, .84], [.15, .50, 0]);
  const velocidadeInicial = 1.75;

  useEffect(() => {
    const el = video.current;
    let frame;
    let quadroVideo;
    let inicio;

    function desacelerar(tempo) {
      inicio ??= tempo;
      const progresso = Math.min((tempo - inicio) / 2200, 1);
      el.playbackRate = 1 + (velocidadeInicial - 1) * (1 - progresso) ** 3;
      if (progresso < 1) frame = requestAnimationFrame(desacelerar);
    }

    function acelerarEntrada() {
      frame = requestAnimationFrame(desacelerar);
      if (typeof el.requestVideoFrameCallback === 'function') {
        quadroVideo = el.requestVideoFrameCallback(() => onFirstFrame());
      } else {
        onFirstFrame();
      }
    }

    el.playbackRate = velocidadeInicial;
    if (el.paused) el.addEventListener('playing', acelerarEntrada, { once: true });
    else acelerarEntrada();

    let visivel = false;
    function atualizarReproducao() {
      if (visivel && !document.hidden) void el.play().catch(() => {});
      else el.pause();
    }

    const limiteVisivel = .01;
    const observer = new IntersectionObserver(([entry]) => {
      visivel = entry.intersectionRatio >= limiteVisivel;
      atualizarReproducao();
    }, { threshold: limiteVisivel });
    observer.observe(el.closest('.hero-art'));
    document.addEventListener('visibilitychange', atualizarReproducao);

    return () => {
      document.removeEventListener('visibilitychange', atualizarReproducao);
      observer.disconnect();
      cancelAnimationFrame(frame);
      if (quadroVideo !== undefined) el.cancelVideoFrameCallback(quadroVideo);
      el.removeEventListener('playing', acelerarEntrada);
    };
  }, [onFirstFrame]);

  return (
    <div className="hero-art" aria-hidden="true">
      <motion.div className="flow-backdrop flow-main" style={{ opacity }}>
        <motion.div className="flow-scene" style={{ x, y, rotate, scale }}>
          <video
            ref={video}
            src="/abertura/media/wxn-animacao-1-loop.mp4"
            autoPlay muted loop playsInline preload="auto"
            onError={onUnavailable}
          />
        </motion.div>
        <motion.div className="flow-ambient" style={{ opacity: luz }} />
        <motion.div className="flow-shade" style={{ opacity: sombra }} />
        <div className="flow-edge" />
      </motion.div>
    </div>
  );
}

function App() {
  const movimentoReduzido = useReducedMotion();
  const abertura = useRef(null);
  const [entrada, setEntrada] = useState('carregando');
  const mostrarTexto = movimentoReduzido || entrada === 'texto';
  const mostrarCarregamento = !movimentoReduzido && entrada === 'carregando';
  const { scrollYProgress } = useScroll({ target: abertura, offset: ['start start', 'end start'] });
  const destacarFitas = useCallback(() => {
    setEntrada(etapa => etapa === 'carregando' ? 'fitas' : etapa);
  }, []);
  const liberarTexto = useCallback(() => setEntrada('texto'), []);

  useEffect(() => {
    if (movimentoReduzido || entrada === 'texto') return;
    const espera = entrada === 'fitas' ? destaqueDasFitas : esperaPelasFitas;
    const timer = window.setTimeout(liberarTexto, espera);
    return () => window.clearTimeout(timer);
  }, [entrada, liberarTexto, movimentoReduzido]);

  return (
    <div className="page">
      <header className="mast">
        <a className="logo" href="/" aria-label="NEXUS início"><span>NEXUS</span></a>
        <nav aria-label="Navegação principal">
          <Magnet padding={65} magnetStrength={4} maxOffset={10}>
            <a className="nav-login" href="/entrar">Entrar <span aria-hidden="true">↗</span></a>
          </Magnet>
        </nav>
      </header>
      <main>
        <div className="opening-sequence" ref={abertura}>
          {!movimentoReduzido && (
            <Flow progress={scrollYProgress} onFirstFrame={destacarFitas} onUnavailable={liberarTexto} />
          )}
          <div className="opening-chapters">
            <section className="chapter hero" aria-labelledby="hero-title">
              {mostrarCarregamento && (
                <div className="hero-loader" role="status" aria-label="Carregando animação de abertura">
                  <span aria-hidden="true" /><span aria-hidden="true" /><span aria-hidden="true" />
                </div>
              )}
              <motion.div
                className="hero-copy"
                initial={false}
                animate={mostrarTexto ? { opacity: 1, y: 0 } : { opacity: 0, y: 16 }}
                transition={{ duration: .55, ease: curvaEntrada }}
              >
                <p className="eyebrow">NEXUS <span> / </span> INTELIGÊNCIA NO ATENDIMENTO</p>
                <h1 id="hero-title">
                  {mostrarTexto && !movimentoReduzido ? (
                    <FoldText text={tituloAbertura} className="hero-title-fold" splitBy="line"
                      trigger="mount" foldAngle={78} duration={.78} stagger={.15}
                      creaseShading={.24} fontSize="inherit" fontWeight="inherit" />
                  ) : (
                    <>Uma conversa começa.<br /><span>O atendimento continua.</span></>
                  )}
                </h1>
                <div className="hero-bottom">
                  <p>Inteligência artificial e pessoas conectadas para acompanhar cada conversa, do início à solução.</p>
                </div>
              </motion.div>
              {mostrarTexto && (
                <a href={movimentoReduzido ? '#cartoes' : '#fitas'} className="scroll-note">
                  Explore o atendimento <span aria-hidden="true">↓</span>
                </a>
              )}
            </section>
            {!movimentoReduzido && <div className="ribbon-chapter" id="fitas" aria-hidden="true" />}
          </div>
        </div>
        <NexusCircularCarousel movimentoReduzido={movimentoReduzido} />
        <JornadaAtendimento />
        <section className="product" aria-labelledby="product-title">
          {!movimentoReduzido && (
            <div className="ascii-background" aria-hidden="true">
              <GradientASCII colors={['#15191c', '#353e43', '#8a989f', '#d4dedf']} shape="horizon" cellSize={18} density={0.8} glyphOpacity={0.85} gradientOpacity={0.35} glow={0.12} speed={0.6} mouseInteraction={false} clickEffect="none" dpr={1} />
            </div>
          )}
          <div className="section-label">O PAINEL NEXUS</div>
          <div className="product-copy">
            <h2 id="product-title">Uma visão clara.<br /><span>Para seguir em frente.</span></h2>
            <p>Acompanhe a fila de conversas, consulte o histórico e tenha o contexto disponível para continuar o atendimento.</p>
          </div>
        </section>
        <section className="closing">
          {!movimentoReduzido && (
            <div className="orb-art" aria-hidden="true">
              <Orb colors={['#d7e0e3', '#8da0aa', '#1b2b34']} backgroundColor="#050505" hoverIntensity={0.8} trail={0.7} rotateOnHover followCursor clickPulse speed={0.7} dpr={1} />
            </div>
          )}
          <motion.div
            className="closing-copy"
            initial={movimentoReduzido ? false : { opacity: 0, y: 30 }}
            whileInView={{ opacity: 1, y: 0 }}
            viewport={{ once: true, amount: .3 }}
            transition={{ type: 'spring', duration: .8, bounce: 0 }}
          >
            <p className="eyebrow">NEXUS · ATENDIMENTO INTELIGENTE</p>
            <h2>Mais contexto.<br /><span>Melhores conversas.</span></h2>
            <Magnet padding={65} magnetStrength={4} maxOffset={10} wrapperClassName="magnet-cta">
              <a className="cta" href="/entrar">Acessar painel <span aria-hidden="true">↗</span></a>
            </Magnet>
          </motion.div>
        </section>
      </main>
      <footer><span>NEXUS · Atendimento inteligente</span><a href="/entrar">Entrar no painel ↗</a></footer>
    </div>
  );
}

createRoot(document.getElementById('root')).render(<App />);
