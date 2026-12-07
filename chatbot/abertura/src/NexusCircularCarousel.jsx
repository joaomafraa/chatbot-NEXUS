import React, { useRef, useState } from 'react';
import { useInView } from 'framer-motion';
import CircularCarousel from './CircularCarousel';
import FoldText from './FoldText';

const media = `${import.meta.env.BASE_URL}media/circular-carousel/`;
const titulo = 'Telas do NEXUS';
const telas = [
  { arquivo: 'atendimentos', title: 'Fila de atendimento', alt: 'Fila de conversas e histórico de mensagens com opção de assumir o atendimento' },
  { arquivo: 'fontes', title: 'Fontes da IA', alt: 'Resposta da IA com a fonte consultada e o trecho do documento' },
  { arquivo: 'solicitacoes', title: 'Solicitações', alt: 'Protocolo de suporte com status, responsável e descrição da solicitação' },
  { arquivo: 'notificacoes', title: 'Notificações', alt: 'Avisos de novos chamados com protocolo, cliente e situação da leitura' },
  { arquivo: 'clientes', title: 'Cadastro de clientes', alt: 'Lista de clientes cadastrados com campo de busca e acesso a planos e serviços' },
  { arquivo: 'planos', title: 'Planos e serviços', alt: 'Planos e serviços de um cliente com situação e período de vigência' },
  { arquivo: 'equipe', title: 'Gestão da equipe', alt: 'Equipe do painel com perfis, situação e controles de acesso' },
  { arquivo: 'documentos', title: 'Documentos da IA', alt: 'Base de conhecimento com área para importar arquivos TXT e Markdown' },
  { arquivo: 'arquivadas', title: 'Conversas arquivadas', alt: 'Conversas encerradas na aba Arquivadas com histórico do atendimento selecionado' }
].map(({ arquivo, ...tela }) => ({ ...tela, src: `${media}${arquivo}.webp` }));

export default function NexusCircularCarousel({ movimentoReduzido }) {
  const area = useRef(null);
  const visivel = useInView(area, { amount: 0.15, once: true });
  const [focado, setFocado] = useState(false);
  const pronto = visivel || movimentoReduzido;

  return (
    <section ref={area} className="ribbon-gallery" id="cartoes" aria-labelledby="titulo-telas"
      onFocus={event => setFocado(event.target.matches(':focus-visible'))}
      onBlur={event => {
        if (!event.currentTarget.contains(event.relatedTarget)) setFocado(false);
      }}>
      <h2 className="ribbon-gallery-title" id="titulo-telas">
        {movimentoReduzido ? titulo : (
          <FoldText text={titulo} splitBy="word" trigger="scroll" foldAngle={78}
            duration={.68} stagger={.085} creaseShading={.24} fontSize="inherit" fontWeight="inherit" />
        )}
      </h2>
      <div className="ribbon-gallery-deck">
        {pronto && (
          <CircularCarousel items={telas} preset="cylinder" intro="none"
            cardWidth={432} aspectRatio={16 / 9} gap={32} curve={0} tilt={-9}
            cornerRadius={10} depthFade={0.62} fadeColor="#090909"
            autoplay={movimentoReduzido || focado ? 'off' : 'drift'}
            speed={7} pauseOnHover stretch={0} draggable={!movimentoReduzido} />
        )}
      </div>
    </section>
  );
}
